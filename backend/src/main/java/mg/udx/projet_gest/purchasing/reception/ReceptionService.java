package mg.udx.projet_gest.purchasing.reception;

import mg.udx.projet_gest.common.audit.AuditRecorder;
import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import mg.udx.projet_gest.identity.user.UserRepository;
import mg.udx.projet_gest.numbering.NumberingService;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderEntity;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderLineEntity;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderRepository;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderService;
import mg.udx.projet_gest.purchasing.reception.dto.ReceptionDtos.ProgressLine;
import mg.udx.projet_gest.purchasing.reception.dto.ReceptionDtos.ReceiptProgress;
import mg.udx.projet_gest.purchasing.reception.dto.ReceptionDtos.ReceptionDto;
import mg.udx.projet_gest.purchasing.reception.dto.ReceptionDtos.ReceptionLinePayload;
import mg.udx.projet_gest.purchasing.reception.dto.ReceptionDtos.ReceptionPayload;
import mg.udx.projet_gest.purchasing.request.PurchaseRequestEntity;
import mg.udx.projet_gest.purchasing.request.RequestStatus;
import mg.udx.projet_gest.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Réceptions partielles ou complètes d'une commande (doc 05 §5.10, FR-P1…FR-P5). */
@Service
public class ReceptionService {

    private final ReceptionRepository receptions;
    private final PurchaseOrderRepository orders;
    private final PurchaseOrderService orderService;
    private final UserRepository users;
    private final NumberingService numbering;
    private final ReceptionPdfService pdfService;
    private final AuditRecorder audit;

    public ReceptionService(ReceptionRepository receptions,
                            PurchaseOrderRepository orders,
                            PurchaseOrderService orderService,
                            UserRepository users,
                            NumberingService numbering,
                            ReceptionPdfService pdfService,
                            AuditRecorder audit) {
        this.receptions = receptions;
        this.orders = orders;
        this.orderService = orderService;
        this.users = users;
        this.numbering = numbering;
        this.pdfService = pdfService;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<ReceptionDto> list(UUID orderId) {
        orderService.requireReadable(orderId);
        return receptions.findByOrderIdOrderByReceptionDateDescCreatedAtDesc(orderId).stream()
                .map(ReceptionDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ReceptionDto get(UUID id) {
        ReceptionEntity reception = require(id);
        orderService.requireReadable(reception.getOrder().getId());
        return ReceptionDto.from(reception);
    }

    @Transactional(readOnly = true)
    public ReceiptProgress progress(UUID orderId) {
        PurchaseOrderEntity order = orderService.requireReadable(orderId);
        List<ReceptionEntity> list = receptions.findByOrderIdOrderByReceptionDateDescCreatedAtDesc(orderId);
        Map<UUID, BigDecimal> received = ReceiptTotals.byLine(list);

        List<ProgressLine> lines = order.getLines().stream()
                .map(line -> {
                    BigDecimal done = received.getOrDefault(line.getId(), BigDecimal.ZERO);
                    return new ProgressLine(line.getId(), line.getDesignation(), line.getQuantity(),
                            done, line.getQuantity().subtract(done), line.getUnit());
                })
                .toList();

        return new ReceiptProgress(orderId, order.getOrderNumber(), ReceiptTotals.ratio(order, received),
                ReceiptTotals.isComplete(order, received), lines,
                list.stream().map(ReceptionDto::from).toList());
    }

    /** Enregistre une réception ; refuse tout dépassement du restant (FR-P3). */
    @Transactional
    public ReceptionDto create(UUID orderId, ReceptionPayload payload) {
        PurchaseOrderEntity order = orders.lockById(orderId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Commande introuvable."));

        if (order.getStatus() != PurchaseOrderEntity.Status.ENVOYEE
                && order.getStatus() != PurchaseOrderEntity.Status.CONFIRMEE
                && order.getStatus() != PurchaseOrderEntity.Status.LIVREE_PARTIELLEMENT) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Une réception n'est possible que sur une commande envoyée, confirmée ou partiellement livrée.");
        }

        List<ReceptionEntity> previous = receptions.findByOrderIdOrderByReceptionDateDescCreatedAtDesc(orderId);
        Map<UUID, BigDecimal> received = ReceiptTotals.byLine(previous);
        Map<UUID, PurchaseOrderLineEntity> orderLines = new LinkedHashMap<>();
        order.getLines().forEach(line -> orderLines.put(line.getId(), line));

        Map<String, String> errors = new LinkedHashMap<>();
        List<ReceptionLineEntity> lines = new ArrayList<>();

        for (int index = 0; index < payload.lines().size(); index++) {
            ReceptionLinePayload item = payload.lines().get(index);
            PurchaseOrderLineEntity orderLine = orderLines.get(item.orderLineId());
            if (orderLine == null) {
                errors.put("lines[" + index + "].orderLineId", "Ligne inconnue pour cette commande");
                continue;
            }
            BigDecimal already = received.getOrDefault(orderLine.getId(), BigDecimal.ZERO);
            BigDecimal remaining = orderLine.getQuantity().subtract(already);
            if (item.quantityReceived().compareTo(remaining) > 0) {
                errors.put("lines[" + index + "].quantityReceived",
                        "Maximum " + remaining.stripTrailingZeros().toPlainString()
                                + " (déjà reçu " + already.stripTrailingZeros().toPlainString() + ")");
            }
            if (item.condition() != null && !List.of("NEUF", "BON", "ENDOMMAGE", "DEFECTUEUX").contains(item.condition())) {
                errors.put("lines[" + index + "].condition", "État inconnu");
            }
        }

        if (!errors.isEmpty()) {
            throw new ApiException(ErrorCode.RECEPTION_EXCEDENTAIRE,
                    "La quantité reçue dépasse le restant commandé.", errors);
        }

        ReceptionEntity reception = new ReceptionEntity();
        reception.setReceptionNumber(numbering.next(NumberingService.DocumentType.RECEPTION));
        reception.setOrder(order);
        reception.setReceptionDate(payload.receptionDate());
        reception.setReceivedBy(users.getReferenceById(SecurityUtils.currentUser().id()));
        reception.setDeliveryNoteNo(payload.deliveryNoteNo());
        reception.setObservations(payload.observations());
        reception.setStatus(ReceptionEntity.Status.PARTIELLE);
        reception.setCreatedAt(Instant.now());

        for (ReceptionLinePayload item : payload.lines()) {
            PurchaseOrderLineEntity orderLine = orderLines.get(item.orderLineId());
            ReceptionLineEntity line = new ReceptionLineEntity();
            line.setOrderLine(orderLine);
            line.setQuantityReceived(item.quantityReceived());
            line.setCondition(item.condition() == null ? "NEUF" : item.condition());
            line.setObservations(item.observations());
            reception.addLine(line);
            received.merge(orderLine.getId(), item.quantityReceived(), BigDecimal::add);
        }

        boolean complete = ReceiptTotals.isComplete(order, received);
        reception.setStatus(complete ? ReceptionEntity.Status.COMPLETE : ReceptionEntity.Status.PARTIELLE);
        receptions.save(reception);

        String before = order.getStatus().name();
        order.setStatus(complete ? PurchaseOrderEntity.Status.LIVREE : PurchaseOrderEntity.Status.LIVREE_PARTIELLEMENT);
        order.setUpdatedAt(Instant.now());
        if (complete) {
            order.setDeliveredAt(Instant.now());
            PurchaseRequestEntity request = order.getRequest();
            request.setStatus(RequestStatus.RECEPTIONNEE);
            request.setUpdatedAt(Instant.now());
        }

        audit.record("COMMANDE", order.getId(), "RECEPTION_CREATE", before, order.getStatus().name(),
                Map.of("reception", reception.getReceptionNumber(),
                        "lines", payload.lines().size(),
                        "complete", complete));

        return ReceptionDto.from(reception);
    }

    @Transactional(readOnly = true)
    public byte[] document(UUID receptionId) {
        return pdfService.render(require(receptionId));
    }

    // ------------------------------------------------------------------- outils

    private ReceptionEntity require(UUID id) {
        return receptions.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Réception introuvable."));
    }

}
