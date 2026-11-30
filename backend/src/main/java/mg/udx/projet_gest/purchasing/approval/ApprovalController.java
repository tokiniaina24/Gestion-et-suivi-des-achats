package mg.udx.projet_gest.purchasing.approval;

import jakarta.validation.Valid;
import mg.udx.projet_gest.purchasing.approval.dto.ApprovalDtos.ApprovalDto;
import mg.udx.projet_gest.purchasing.approval.dto.ApprovalDtos.ApprovePayload;
import mg.udx.projet_gest.purchasing.approval.dto.ApprovalDtos.PendingApproval;
import mg.udx.projet_gest.purchasing.approval.dto.ApprovalDtos.RejectPayload;
import mg.udx.projet_gest.purchasing.request.PurchaseRequestService;
import mg.udx.projet_gest.purchasing.request.dto.RequestDtos.RequestDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Validation des demandes — doc 05 §5.7. */
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasAnyRole('RESPONSABLE','ADMINISTRATEUR','AUDITEUR')")
public class ApprovalController {

    private final ApprovalService approvalService;
    private final PurchaseRequestService requestService;

    public ApprovalController(ApprovalService approvalService, PurchaseRequestService requestService) {
        this.approvalService = approvalService;
        this.requestService = requestService;
    }

    @GetMapping("/approvals/pending")
    public List<PendingApproval> pending() {
        return approvalService.pending();
    }

    @GetMapping("/purchase-requests/{id}/approvals")
    public List<ApprovalDto> history(@PathVariable UUID id) {
        // Contrôle de périmètre : lève 404 si la demande est hors portée.
        requestService.get(id);
        return approvalService.history(id);
    }

    @PostMapping("/approvals/{id}/approve")
    public RequestDetail approve(@PathVariable UUID id, @RequestBody(required = false) @Valid ApprovePayload payload) {
        return approvalService.approve(id, payload == null ? null : payload.comment());
    }

    @PostMapping("/approvals/{id}/reject")
    public RequestDetail reject(@PathVariable UUID id, @RequestBody @Valid RejectPayload payload) {
        return approvalService.reject(id, payload.comment());
    }
}
