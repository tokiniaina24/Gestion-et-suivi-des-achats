package mg.udx.projet_gest.purchasing.order;

import mg.udx.projet_gest.catalog.supplier.SupplierRepository;
import mg.udx.projet_gest.common.audit.AuditRecorder;
import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import mg.udx.projet_gest.identity.auth.AppUserDetails;
import mg.udx.projet_gest.identity.user.UserRepository;
import mg.udx.projet_gest.numbering.NumberingService;
import mg.udx.projet_gest.purchasing.quote.QuoteEntity;
import mg.udx.projet_gest.purchasing.quote.dto.QuoteDtos.OrderDto;
import mg.udx.projet_gest.purchasing.quote.dto.QuoteDtos.ReceiptRef;
import mg.udx.projet_gest.purchasing.reception.ReceiptTotals;
import mg.udx.projet_gest.purchasing.reception.ReceptionEntity;
import mg.udx.projet_gest.purchasing.reception.ReceptionRepository;
import mg.udx.projet_gest.purchasing.request.PurchaseRequestEntity;
import mg.udx.projet_gest.purchasing.request.PurchaseRequestLineEntity;
import mg.udx.projet_gest.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Commandes : création depuis un devis retenu, répartition des prix par ligne. */
@Service
public class PurchaseOrderService {

    private final PurchaseOrderRepository orders;
    private final SupplierRepository suppliers;
    private final UserRepository users;
    private final NumberingService numbering;
    private final AuditRecorder audit;
    private final OrderPdfService pdfService;
    private final ReceptionRepository receptions;
    private final mg.udx.projet_gest.notification.NotificationService notifications;

    public PurchaseOrderService(PurchaseOrderRepository orders,
                                SupplierRepository suppliers,
                                UserRepository users,
                                NumberingService numbering,
                                AuditRecorder audit,
                                OrderPdfService pdfService,
                                ReceptionRepository receptions,
                                mg.udx.projet_gest.notification.NotificationService notifications) {
        this.orders = orders;
        this.suppliers = suppliers;
        this.users = users;
        this.numbering = numbering;
        this.audit = audit;
        this.pdfService = pdfService;
        this.receptions = receptions;
        this.notifications = notifications;
    }

    /**
     * Crée la commande préparée : le montant du devis est réparti sur les lignes
     * de la demande au prorata de leurs estimations, la dernière ligne absorbant
     * l'arrondi pour que Σ lignes = montant du devis, au centime près.
     */
    @Transactional
    public PurchaseOrderEntity createFromQuote(PurchaseRequestEntity request, QuoteEntity quote) {
        AppUserDetails actor = SecurityUtils.currentUser();

        PurchaseOrderEntity order = new PurchaseOrderEntity();
        order.setOrderNumber(numbering.next(NumberingService.DocumentType.COMMANDE));
        order.setRequest(request);
        order.setQuote(quote);
        order.setSupplier(quote.getSupplier());
        order.setStatus(PurchaseOrderEntity.Status.PREPAREE);
        order.setOrderDate(java.time.LocalDate.now());
        order.setTotalAmount(quote.getAmount());
        order.setExpectedDelivery(java.time.LocalDate.now().plusDays(quote.getLeadTimeDays()));
        order.setCreatedBy(users.getReferenceById(actor.id()));
        order.setCreatedAt(Instant.now());

        List<PurchaseRequestLineEntity> requestLines = request.getLines();
        BigDecimal requestTotal = requestLines.stream()
                .map(PurchaseRequestLineEntity::estimatedTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal allocated = BigDecimal.ZERO;
        int index = 1;
        for (int i = 0; i < requestLines.size(); i++) {
            PurchaseRequestLineEntity source = requestLines.get(i);
            boolean last = i == requestLines.size() - 1;

            BigDecimal lineAmount;
            if (last) {
                lineAmount = quote.getAmount().subtract(allocated);
            } else if (requestTotal.compareTo(BigDecimal.ZERO) > 0) {
                lineAmount = quote.getAmount()
                        .multiply(source.estimatedTotal())
                        .divide(requestTotal, 2, RoundingMode.HALF_UP);
            } else {
                lineAmount = quote.getAmount()
                        .divide(BigDecimal.valueOf(requestLines.size()), 2, RoundingMode.HALF_UP);
            }
            allocated = allocated.add(lineAmount);

            PurchaseOrderLineEntity line = new PurchaseOrderLineEntity();
            line.setLineNo(index++);
            line.setRequestLine(source);
            line.setItem(source.getItem());
            line.setDesignation(source.getDesignation());
            line.setQuantity(source.getQuantity());
            line.setUnit(source.getUnit());
            line.setLineAmount(lineAmount);
            line.setUnitPrice(lineAmount.divide(source.getQuantity(), 2, RoundingMode.HALF_UP));
            order.addLine(line);
        }

        orders.save(order);

        audit.record("COMMANDE", order.getId(), "ORDER_CREATE", null, order.getStatus().name(),
                Map.of("number", order.getOrderNumber(),
                        "request", request.getRequestNumber(),
                        "supplier", quote.getSupplier().getCompanyName(),
                        "amount", quote.getAmount()));

        return order;
    }

    @Transactional(readOnly = true)
    public List<OrderDto> byRequest(UUID requestId) {
        return orders.findByRequestId(requestId).stream().map(OrderDto::from).toList();
    }

    @Transactional(readOnly = true)
    public mg.udx.projet_gest.common.web.PageResponse<OrderDto> list(OrderFilter filter, int page, int size) {
        AppUserDetails actor = SecurityUtils.currentUser();
        var pageable = org.springframework.data.domain.PageRequest.of(
                Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                org.springframework.data.domain.Sort.by(
                        org.springframework.data.domain.Sort.Direction.DESC, "orderDate")
                        .and(org.springframework.data.domain.Sort.by(
                                org.springframework.data.domain.Sort.Direction.DESC, "createdAt")));
        return mg.udx.projet_gest.common.web.PageResponse.of(
                orders.findAll(filter.toSpecification(actor), pageable), this::toDto);
    }

    // ----------------------------------------------------------------- transitions

    @Transactional
    public OrderDto send(UUID id) {
        PurchaseOrderEntity order = requireForWrite(id);
        if (order.getStatus() != PurchaseOrderEntity.Status.PREPAREE) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Seule une commande préparée peut être envoyée au fournisseur.");
        }
        order.setStatus(PurchaseOrderEntity.Status.ENVOYEE);
        order.setSentAt(Instant.now());
        order.setUpdatedAt(Instant.now());
        audit.record("COMMANDE", order.getId(), "ORDER_SEND", "PREPAREE", "ENVOYEE",
                Map.of("number", order.getOrderNumber()));
        return toDto(order);
    }

    @Transactional
    public OrderDto confirm(UUID id) {
        PurchaseOrderEntity order = requireForWrite(id);
        if (order.getStatus() != PurchaseOrderEntity.Status.ENVOYEE) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Seule une commande envoyée peut être confirmée par le fournisseur.");
        }
        order.setStatus(PurchaseOrderEntity.Status.CONFIRMEE);
        order.setConfirmedAt(Instant.now());
        order.setUpdatedAt(Instant.now());
        audit.record("COMMANDE", order.getId(), "ORDER_CONFIRM", "ENVOYEE", "CONFIRMEE",
                Map.of("number", order.getOrderNumber()));

        notifications.notifyRole("GESTIONNAIRE",
                order.getRequest().getAgency() == null ? null : order.getRequest().getAgency().getId(),
                "RECEPTION_ATTENDUE", "Réception attendue : " + order.getOrderNumber(),
                order.getSupplier().getCompanyName() + " — livraison prévue le "
                        + (order.getExpectedDelivery() == null ? "—" : order.getExpectedDelivery()),
                "/commandes/" + order.getId());

        return toDto(order);
    }

    @Transactional
    public OrderDto cancel(UUID id, String reason) {
        PurchaseOrderEntity order = requireForWrite(id);
        if (order.getStatus() != PurchaseOrderEntity.Status.PREPAREE
                && order.getStatus() != PurchaseOrderEntity.Status.ENVOYEE) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Une commande ne peut être annulée qu'avant toute réception.");
        }
        String before = order.getStatus().name();
        order.setStatus(PurchaseOrderEntity.Status.ANNULEE);
        order.setUpdatedAt(Instant.now());
        audit.record("COMMANDE", order.getId(), "ORDER_CANCEL", before, "ANNULEE",
                Map.of("number", order.getOrderNumber(), "reason", reason == null ? "" : reason));
        return toDto(order);
    }

    @Transactional
    public OrderDto close(UUID id) {
        PurchaseOrderEntity order = requireForWrite(id);
        if (order.getStatus() != PurchaseOrderEntity.Status.LIVREE) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Seule une commande livrée peut être clôturée.");
        }
        order.setStatus(PurchaseOrderEntity.Status.CLOTUREE);
        order.setClosedAt(Instant.now());
        order.setUpdatedAt(Instant.now());
        audit.record("COMMANDE", order.getId(), "ORDER_CLOSE", "LIVREE", "CLOTUREE",
                Map.of("number", order.getOrderNumber()));
        return toDto(order);
    }

    @Transactional(readOnly = true)
    public PurchaseOrderEntity requireReadable(UUID id) {
        PurchaseOrderEntity order = orders.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Commande introuvable."));
        assertCanRead(order, SecurityUtils.currentUser());
        return order;
    }

    private PurchaseOrderEntity requireForWrite(UUID id) {
        return orders.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Commande introuvable."));
    }

    private void assertCanRead(PurchaseOrderEntity order, AppUserDetails actor) {
        List<String> roles = actor.roleCodes();
        if (roles.contains("ADMINISTRATEUR") || roles.contains("GESTIONNAIRE") || roles.contains("AUDITEUR")) {
            return;
        }
        if (roles.contains("RESPONSABLE") && actor.agencyId() != null
                && order.getRequest().getAgency() != null
                && actor.agencyId().equals(order.getRequest().getAgency().getId())) {
            return;
        }
        if (order.getRequest().getRequester().getId().equals(actor.id())) {
            return;
        }
        throw new ApiException(ErrorCode.NOT_FOUND, "Commande introuvable.");
    }

    /**
     * Projection d'une commande, enrichie de l'avancement de réception
     * (quantité reçue et restant par ligne, réceptions associées).
     */
    public OrderDto toDto(PurchaseOrderEntity order) {
        List<ReceptionEntity> list = receptions.findByOrderIdOrderByReceptionDateDescCreatedAtDesc(order.getId());
        List<ReceiptRef> refs = list.stream()
                .filter(reception -> reception.getStatus() != ReceptionEntity.Status.ANNULEE)
                .map(reception -> new ReceiptRef(reception.getId(), reception.getReceptionNumber(),
                        reception.getReceptionDate(), reception.getStatus().name()))
                .toList();
        return OrderDto.from(order, ReceiptTotals.byLine(list), refs);
    }

    @Transactional(readOnly = true)
    public OrderDto get(UUID id) {
        return toDto(requireReadable(id));
    }

    /** Le rendu a lieu dans la transaction : les associations sont encore chargées. */
    @Transactional(readOnly = true)
    public byte[] document(UUID id) {
        return pdfService.render(requireReadable(id));
    }
}
