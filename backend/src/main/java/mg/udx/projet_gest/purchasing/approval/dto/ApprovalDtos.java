package mg.udx.projet_gest.purchasing.approval.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class ApprovalDtos {

    private ApprovalDtos() {
    }

    /** Ligne de la file d'attente du validateur. */
    public record PendingApproval(
            UUID approvalId,
            int level,
            UUID requestId,
            String requestNumber,
            String subject,
            String requesterName,
            String agencyName,
            String serviceName,
            String priority,
            BigDecimal estimatedBudget,
            Instant submittedAt,
            Instant waitingSince
    ) {
    }

    public record ApprovePayload(String comment) {
    }

    public record RejectPayload(String comment) {
    }

    public record ApprovalDto(
            UUID id,
            int level,
            String decision,
            String approverName,
            String comment,
            Instant decidedAt,
            Instant createdAt
    ) {
    }

    public record TimelineEntry(
            long id,
            String action,
            String statusBefore,
            String statusAfter,
            String actorName,
            Instant createdAt,
            String payload
    ) {
    }
}
