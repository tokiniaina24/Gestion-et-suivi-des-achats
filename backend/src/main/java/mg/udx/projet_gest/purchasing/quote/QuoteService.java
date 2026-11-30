package mg.udx.projet_gest.purchasing.quote;

import mg.udx.projet_gest.catalog.supplier.SupplierEntity;
import mg.udx.projet_gest.catalog.supplier.SupplierRepository;
import mg.udx.projet_gest.common.audit.AuditRecorder;
import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import mg.udx.projet_gest.identity.auth.AppUserDetails;
import mg.udx.projet_gest.identity.user.UserRepository;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderEntity;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderService;
import mg.udx.projet_gest.purchasing.quote.dto.QuoteDtos.Comparison;
import mg.udx.projet_gest.purchasing.quote.dto.QuoteDtos.ComparisonLine;
import mg.udx.projet_gest.purchasing.quote.dto.QuoteDtos.OrderDto;
import mg.udx.projet_gest.purchasing.quote.dto.QuoteDtos.QuoteDto;
import mg.udx.projet_gest.purchasing.quote.dto.QuoteDtos.QuotePayload;
import mg.udx.projet_gest.purchasing.request.PurchaseRequestEntity;
import mg.udx.projet_gest.purchasing.request.PurchaseRequestService;
import mg.udx.projet_gest.purchasing.request.RequestStatus;
import mg.udx.projet_gest.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Devis fournisseurs, comparaison et sélection (doc 05 §5.8). */
@Service
public class QuoteService {

    private final QuoteRepository quotes;
    private final SupplierRepository suppliers;
    private final UserRepository users;
    private final PurchaseRequestService requestService;
    private final PurchaseOrderService orderService;
    private final AuditRecorder audit;

    public QuoteService(QuoteRepository quotes,
                        SupplierRepository suppliers,
                        UserRepository users,
                        PurchaseRequestService requestService,
                        PurchaseOrderService orderService,
                        AuditRecorder audit) {
        this.quotes = quotes;
        this.suppliers = suppliers;
        this.users = users;
        this.requestService = requestService;
        this.orderService = orderService;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<QuoteDto> list(UUID requestId) {
        requestService.get(requestId);
        return quotes.findByRequestIdOrderByAmountAsc(requestId).stream().map(QuoteDto::from).toList();
    }

    @Transactional
    public QuoteDto create(UUID requestId, QuotePayload payload) {
        PurchaseRequestEntity request = requestService.require(requestId);
        assertQuotesAllowed(request);

        SupplierEntity supplier = suppliers.findByIdAndDeletedAtIsNull(payload.supplierId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Fournisseur introuvable."));

        quotes.findByRequestIdAndSupplierId(requestId, payload.supplierId()).ifPresent(existing -> {
            throw new ApiException(ErrorCode.DUPLICATE_QUOTE,
                    "Un devis existe déjà pour ce fournisseur sur cette demande.");
        });

        AppUserDetails actor = SecurityUtils.currentUser();
        RequestStatus before = request.getStatus();
        QuoteEntity quote = new QuoteEntity();
        quote.setRequest(request);
        quote.setSupplier(supplier);
        quote.setAmount(payload.amount());
        quote.setLeadTimeDays(payload.leadTimeDays());
        quote.setReceivedOn(payload.receivedOn() == null ? LocalDate.now() : payload.receivedOn());
        quote.setValidUntil(payload.validUntil());
        quote.setComment(payload.comment());
        quote.setStatus(QuoteEntity.Status.RECU);
        quote.setCreatedBy(users.getReferenceById(actor.id()));
        quote.setCreatedAt(Instant.now());
        quotes.save(quote);

        request.setStatus(RequestStatus.DEVIS_RECUS);
        request.setUpdatedAt(Instant.now());

        audit.record("DEMANDE", request.getId(), "QUOTE_ADD", before.name(),
                RequestStatus.DEVIS_RECUS.name(),
                Map.of("supplier", supplier.getCompanyName(), "amount", payload.amount(),
                        "leadTimeDays", payload.leadTimeDays()));

        return QuoteDto.from(quote);
    }

    @Transactional
    public QuoteDto update(UUID quoteId, QuotePayload payload) {
        QuoteEntity quote = requireEditable(quoteId);
        SupplierEntity supplier = suppliers.findByIdAndDeletedAtIsNull(payload.supplierId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Fournisseur introuvable."));

        if (!quote.getSupplier().getId().equals(payload.supplierId())) {
            quotes.findByRequestIdAndSupplierId(quote.getRequest().getId(), payload.supplierId())
                    .ifPresent(other -> {
                        throw new ApiException(ErrorCode.DUPLICATE_QUOTE,
                                "Un devis existe déjà pour ce fournisseur sur cette demande.");
                    });
        }

        quote.setSupplier(supplier);
        quote.setAmount(payload.amount());
        quote.setLeadTimeDays(payload.leadTimeDays());
        quote.setReceivedOn(payload.receivedOn() == null ? quote.getReceivedOn() : payload.receivedOn());
        quote.setValidUntil(payload.validUntil());
        quote.setComment(payload.comment());
        quote.setUpdatedAt(Instant.now());

        audit.record("DEMANDE", quote.getRequest().getId(), "QUOTE_UPDATE", null, null,
                Map.of("quote", quote.getId().toString(), "amount", payload.amount()));

        return QuoteDto.from(quote);
    }

    @Transactional
    public void delete(UUID quoteId) {
        QuoteEntity quote = requireEditable(quoteId);
        UUID requestId = quote.getRequest().getId();
        quotes.delete(quote);
        audit.record("DEMANDE", requestId, "QUOTE_DELETE", null, null,
                Map.of("quote", quoteId.toString(), "supplier", quote.getSupplier().getCompanyName()));
    }

    @Transactional(readOnly = true)
    public Comparison comparison(UUID requestId) {
        PurchaseRequestEntity request = requestService.require(requestId);
        List<QuoteEntity> list = quotes.findByRequestIdOrderByAmountAsc(requestId);

        BigDecimal lowest = list.stream().map(QuoteEntity::getAmount)
                .min(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        Integer shortest = list.stream().map(QuoteEntity::getLeadTimeDays)
                .min(Comparator.naturalOrder()).orElse(null);

        List<ComparisonLine> lines = list.stream().map(quote -> new ComparisonLine(
                quote.getId(),
                new mg.udx.projet_gest.purchasing.quote.dto.QuoteDtos.SupplierRef(
                        quote.getSupplier().getId(), quote.getSupplier().getCompanyName()),
                quote.getAmount(),
                quote.getLeadTimeDays(),
                quote.getStatus().name(),
                quote.getAmount().subtract(lowest),
                shortest == null ? 0 : quote.getLeadTimeDays() - shortest,
                request.getEstimatedBudget() == null ? BigDecimal.ZERO
                        : request.getEstimatedBudget().subtract(quote.getAmount()),
                request.getEstimatedBudget() == null
                        || quote.getAmount().compareTo(request.getEstimatedBudget()) <= 0
        )).toList();

        return new Comparison(requestId, request.getEstimatedBudget(), lowest, shortest, lines);
    }

    /** Retient un devis, écarte les autres et crée la commande préparée. */
    @Transactional
    public OrderDto retain(UUID quoteId) {
        QuoteEntity quote = quotes.findById(quoteId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Devis introuvable."));

        PurchaseRequestEntity request = quote.getRequest();
        if (request.getStatus() != RequestStatus.DEVIS_RECUS
                && request.getStatus() != RequestStatus.CONSULTATION_FOURNISSEURS) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "La demande doit être au stade des devis reçus.");
        }
        if (quote.getStatus() != QuoteEntity.Status.RECU) {
            throw new ApiException(ErrorCode.CONFLICT, "Ce devis a déjà été traité.");
        }
        if (request.getEstimatedBudget() != null
                && quote.getAmount().compareTo(request.getEstimatedBudget()) > 0
                && (quote.getComment() == null || quote.getComment().isBlank())) {
            throw new ApiException(ErrorCode.BUDGET_EXCEEDED,
                    "Le devis dépasse le budget estimatif : justifiez ce dépassement dans le commentaire du devis.",
                    Map.of("amount", "Au-delà du budget de " + request.getEstimatedBudget().toPlainString()));
        }

        quote.setStatus(QuoteEntity.Status.RETENU);
        quote.setUpdatedAt(Instant.now());
        quotes.findByRequestIdOrderByAmountAsc(request.getId()).stream()
                .filter(other -> !other.getId().equals(quote.getId()))
                .filter(other -> other.getStatus() == QuoteEntity.Status.RECU)
                .forEach(other -> {
                    other.setStatus(QuoteEntity.Status.ECARTE);
                    other.setUpdatedAt(Instant.now());
                });

        audit.record("DEMANDE", request.getId(), "QUOTE_RETAIN", RequestStatus.DEVIS_RECUS.name(),
                RequestStatus.FOURNISSEUR_RETENU.name(),
                Map.of("supplier", quote.getSupplier().getCompanyName(), "amount", quote.getAmount()));

        request.setStatus(RequestStatus.FOURNISSEUR_RETENU);
        request.setUpdatedAt(Instant.now());

        PurchaseOrderEntity order = orderService.createFromQuote(request, quote);
        request.setStatus(RequestStatus.COMMANDE_PASSEE);
        request.setUpdatedAt(Instant.now());

        return orderService.toDto(order);
    }

    // ------------------------------------------------------------------- outils

    private QuoteEntity requireEditable(UUID quoteId) {
        QuoteEntity quote = quotes.findById(quoteId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Devis introuvable."));
        if (quote.getStatus() != QuoteEntity.Status.RECU) {
            throw new ApiException(ErrorCode.CONFLICT, "Un devis retenu ou écarté n'est plus modifiable.");
        }
        return quote;
    }

    private void assertQuotesAllowed(PurchaseRequestEntity request) {
        RequestStatus status = request.getStatus();
        if (status != RequestStatus.VALIDEE
                && status != RequestStatus.CONSULTATION_FOURNISSEURS
                && status != RequestStatus.DEVIS_RECUS) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Les devis ne peuvent être saisis qu'après validation de la demande.");
        }
    }
}
