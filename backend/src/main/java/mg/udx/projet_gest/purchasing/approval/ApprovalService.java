package mg.udx.projet_gest.purchasing.approval;

import mg.udx.projet_gest.common.audit.AuditRecorder;
import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import mg.udx.projet_gest.identity.auth.AppUserDetails;
import mg.udx.projet_gest.identity.user.UserRepository;
import mg.udx.projet_gest.purchasing.approval.dto.ApprovalDtos.ApprovalDto;
import mg.udx.projet_gest.purchasing.approval.dto.ApprovalDtos.PendingApproval;
import mg.udx.projet_gest.purchasing.request.PurchaseRequestEntity;
import mg.udx.projet_gest.purchasing.request.PurchaseRequestRepository;
import mg.udx.projet_gest.purchasing.request.RequestStatus;
import mg.udx.projet_gest.purchasing.request.dto.RequestDtos.RequestDetail;
import mg.udx.projet_gest.security.SecurityUtils;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Validation des demandes (docs/specs/03-roles-workflows.md §3.3, T5–T8) :
 * un seul niveau à la fois, séparation des tâches, journalisation systématique.
 */
@Service
public class ApprovalService {

    private final ApprovalRepository approvals;
    private final PurchaseRequestRepository requests;
    private final UserRepository users;
    private final AuditRecorder audit;
    private final JdbcClient jdbcClient;
    private final mg.udx.projet_gest.notification.NotificationService notifications;

    public ApprovalService(ApprovalRepository approvals,
                           PurchaseRequestRepository requests,
                           UserRepository users,
                           AuditRecorder audit,
                           JdbcClient jdbcClient,
                           mg.udx.projet_gest.notification.NotificationService notifications) {
        this.approvals = approvals;
        this.requests = requests;
        this.users = users;
        this.audit = audit;
        this.jdbcClient = jdbcClient;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<PendingApproval> pending() {
        AppUserDetails actor = SecurityUtils.currentUser();
        UUID agencyScope = actor.roleCodes().contains("ADMINISTRATEUR") ? null : actor.agencyId();

        return jdbcClient.sql("""
                        select a.id            as approval_id,
                               a.level         as level,
                               pr.id           as request_id,
                               pr.request_number,
                               pr.subject,
                               pr.estimated_budget,
                               pr.priority,
                               pr.submitted_at,
                               u.first_name || ' ' || u.last_name as requester_name,
                               ag.name         as agency_name,
                               s.name          as service_name
                        from approvals a
                        join purchase_requests pr on pr.id = a.request_id
                        join users u on u.id = pr.requester_id
                        left join agencies ag on ag.id = pr.agency_id
                        left join services s on s.id = pr.service_id
                        where a.decision = 'EN_ATTENTE'
                          and pr.status = 'EN_ATTENTE_VALIDATION'
                          and pr.deleted_at is null
                          and a.level = (select min(a2.level) from approvals a2
                                         where a2.request_id = pr.id and a2.decision = 'EN_ATTENTE')
                          and (cast(:agencyId as uuid) is null or pr.agency_id = cast(:agencyId as uuid))
                        order by pr.submitted_at asc
                        """)
                .param("agencyId", agencyScope)
                .query((rs, rowNum) -> new PendingApproval(
                        rs.getObject("approval_id", UUID.class),
                        rs.getInt("level"),
                        rs.getObject("request_id", UUID.class),
                        rs.getString("request_number"),
                        rs.getString("subject"),
                        rs.getString("requester_name"),
                        rs.getString("agency_name"),
                        rs.getString("service_name"),
                        rs.getString("priority"),
                        rs.getBigDecimal("estimated_budget"),
                        rs.getTimestamp("submitted_at") == null ? null : rs.getTimestamp("submitted_at").toInstant(),
                        rs.getTimestamp("submitted_at") == null ? null : rs.getTimestamp("submitted_at").toInstant()))
                .list();
    }

    @Transactional(readOnly = true)
    public List<ApprovalDto> history(UUID requestId) {
        return approvals.findByRequestIdOrderByLevelAsc(requestId).stream()
                .map(entity -> new ApprovalDto(
                        entity.getId(),
                        entity.getLevel(),
                        entity.getDecision().name(),
                        entity.getApprover() == null ? null
                                : entity.getApprover().getFirstName() + " " + entity.getApprover().getLastName(),
                        entity.getComment(),
                        entity.getDecidedAt(),
                        entity.getCreatedAt()))
                .toList();
    }

    @Transactional
    public RequestDetail approve(UUID approvalId, String comment) {
        ApprovalEntity approval = requireActionable(approvalId);
        PurchaseRequestEntity request = approval.getRequest();
        AppUserDetails actor = SecurityUtils.currentUser();

        assertCanValidate(request, actor);
        if (alreadyDecidedBy(approval.getRequest().getId(), actor.id())) {
            throw new ApiException(ErrorCode.CONFLICT, "Vous avez déjà traité cette demande.");
        }

        approval.setDecision(ApprovalEntity.Decision.APPROUVE);
        approval.setApprover(users.getReferenceById(actor.id()));
        approval.setComment(comment);
        approval.setDecidedAt(Instant.now());

        boolean stillPending = approvals.findByRequestIdOrderByLevelAsc(request.getId()).stream()
                .anyMatch(candidate -> candidate.getDecision() == ApprovalEntity.Decision.EN_ATTENTE);

        String before = request.getStatus().name();
        if (!stillPending) {
            request.setStatus(RequestStatus.VALIDEE);
            request.setValidatedAt(Instant.now());
            request.setUpdatedAt(Instant.now());
        }

        audit.record("DEMANDE", request.getId(), "APPROVE", before, request.getStatus().name(),
                Map.of("level", approval.getLevel(), "comment", comment == null ? "" : comment));

        notifications.notifyUser(request.getRequester().getId(), "DEMANDE_APPROUVEE",
                "Demande approuvée : " + request.getRequestNumber(),
                "Niveau " + approval.getLevel() + " validé" + (comment == null ? "" : " — " + comment),
                "/demandes/" + request.getId());
        if (request.getStatus() == RequestStatus.VALIDEE) {
            notifications.notifyRole("GESTIONNAIRE", null, "DEMANDE_VALIDEE",
                    "Demande validée à traiter : " + request.getRequestNumber(),
                    request.getSubject(), "/demandes/" + request.getId());
        }

        return RequestDetail.from(request);
    }

    @Transactional
    public RequestDetail reject(UUID approvalId, String comment) {
        ApprovalEntity approval = requireActionable(approvalId);
        PurchaseRequestEntity request = approval.getRequest();
        AppUserDetails actor = SecurityUtils.currentUser();

        if (comment == null || comment.trim().length() < 10) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "Un rejet doit être motivé (10 caractères minimum).",
                    Map.of("comment", "Motif obligatoire"));
        }
        assertCanValidate(request, actor);

        approval.setDecision(ApprovalEntity.Decision.REJETE);
        approval.setApprover(users.getReferenceById(actor.id()));
        approval.setComment(comment.trim());
        approval.setDecidedAt(Instant.now());

        String before = request.getStatus().name();
        request.setStatus(RequestStatus.REJETEE);
        request.setRejectionReason(comment.trim());
        request.setRejectedAt(Instant.now());
        request.setUpdatedAt(Instant.now());

        audit.record("DEMANDE", request.getId(), "REJECT", before, "REJETEE",
                Map.of("level", approval.getLevel(), "comment", comment.trim()));

        notifications.notifyUser(request.getRequester().getId(), "DEMANDE_REJETEE",
                "Demande rejetée : " + request.getRequestNumber(),
                comment.trim(), "/demandes/" + request.getId());

        return RequestDetail.from(request);
    }

    // ------------------------------------------------------------------- outils

    private ApprovalEntity requireActionable(UUID approvalId) {
        ApprovalEntity approval = approvals.findById(approvalId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Validation introuvable."));

        PurchaseRequestEntity request = approval.getRequest();
        if (request.getStatus() != RequestStatus.EN_ATTENTE_VALIDATION) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Cette demande n'est plus en attente de validation.");
        }
        if (approval.getDecision() != ApprovalEntity.Decision.EN_ATTENTE) {
            throw new ApiException(ErrorCode.CONFLICT, "Cette validation a déjà été tranchée.");
        }
        boolean lowerPending = approvals.findByRequestIdOrderByLevelAsc(request.getId()).stream()
                .anyMatch(candidate -> candidate.getLevel() < approval.getLevel()
                        && candidate.getDecision() == ApprovalEntity.Decision.EN_ATTENTE);
        if (lowerPending) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Le niveau précédent doit être validé avant celui-ci.");
        }
        return approval;
    }

    private void assertCanValidate(PurchaseRequestEntity request, AppUserDetails actor) {
        if (request.getRequester().getId().equals(actor.id())) {
            throw new ApiException(ErrorCode.SELF_VALIDATION,
                    "Vous ne pouvez pas valider votre propre demande.");
        }
        List<String> roles = actor.roleCodes();
        boolean admin = roles.contains("ADMINISTRATEUR");
        boolean responsable = roles.contains("RESPONSABLE");
        if (!admin && !responsable) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Votre rôle ne permet pas de valider.");
        }
        if (!admin && responsable
                && actor.agencyId() != null
                && request.getAgency() != null
                && !Objects.equals(request.getAgency().getId(), actor.agencyId())) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Demande introuvable.");
        }
    }

    private boolean alreadyDecidedBy(UUID requestId, UUID actorId) {
        return approvals.findByRequestIdOrderByLevelAsc(requestId).stream()
                .anyMatch(candidate -> candidate.getApprover() != null
                        && candidate.getApprover().getId().equals(actorId)
                        && candidate.getDecision() != ApprovalEntity.Decision.EN_ATTENTE);
    }
}
