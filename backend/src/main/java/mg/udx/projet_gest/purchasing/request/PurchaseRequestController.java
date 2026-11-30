package mg.udx.projet_gest.purchasing.request;

import jakarta.validation.Valid;
import mg.udx.projet_gest.common.audit.AuditQueryService;
import mg.udx.projet_gest.common.web.PageResponse;
import mg.udx.projet_gest.purchasing.approval.dto.ApprovalDtos.TimelineEntry;
import mg.udx.projet_gest.purchasing.request.dto.RequestDtos.RequestDetail;
import mg.udx.projet_gest.purchasing.request.dto.RequestDtos.RequestPayload;
import mg.udx.projet_gest.purchasing.request.dto.RequestDtos.RequestSummary;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Demandes d'achat — doc 05 §5.6. */
@RestController
@RequestMapping("/api/v1/purchase-requests")
public class PurchaseRequestController {

    private final PurchaseRequestService requestService;
    private final AuditQueryService auditQueryService;

    public PurchaseRequestController(PurchaseRequestService requestService, AuditQueryService auditQueryService) {
        this.requestService = requestService;
        this.auditQueryService = auditQueryService;
    }

    @GetMapping
    public PageResponse<RequestSummary> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(required = false) UUID requesterId,
            @RequestParam(required = false) UUID agencyId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) UUID supplierId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        RequestFilter filter = new RequestFilter(q, status, requesterId, agencyId, serviceId,
                categoryId, from, to, minAmount, maxAmount, priority, supplierId);
        return requestService.list(filter, page, size);
    }

    @GetMapping("/{id}")
    public RequestDetail get(@PathVariable UUID id) {
        return requestService.get(id);
    }

    /** Timeline : journal d'audit de la demande (doc 05 §5.6). */
    @GetMapping("/{id}/timeline")
    public java.util.List<TimelineEntry> timeline(@PathVariable UUID id) {
        requestService.get(id); // contrôle de périmètre
        return auditQueryService.timeline("DEMANDE", id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('DEMANDEUR','GESTIONNAIRE','ADMINISTRATEUR')")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestDetail create(@Valid @RequestBody RequestPayload payload) {
        return requestService.create(payload);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('DEMANDEUR','GESTIONNAIRE','ADMINISTRATEUR')")
    public RequestDetail update(@PathVariable UUID id, @Valid @RequestBody RequestPayload payload) {
        return requestService.update(id, payload);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('DEMANDEUR','GESTIONNAIRE','ADMINISTRATEUR')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        requestService.delete(id);
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAnyRole('DEMANDEUR','GESTIONNAIRE','ADMINISTRATEUR')")
    public RequestDetail submit(@PathVariable UUID id) {
        return requestService.submit(id);
    }
}
