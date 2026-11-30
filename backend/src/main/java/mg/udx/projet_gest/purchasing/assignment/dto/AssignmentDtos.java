package mg.udx.projet_gest.purchasing.assignment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import mg.udx.projet_gest.purchasing.assignment.AssignmentEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class AssignmentDtos {

    private AssignmentDtos() {
    }

    public record Ref(UUID id, String name) {
    }

    public record CreatePayload(
            @NotNull UUID receptionLineId,
            @Size(max = 200) String assetName,
            @Size(max = 40) String inventoryNumber,
            UUID userId,
            UUID serviceId,
            String condition,
            LocalDate assignedOn,
            @Size(max = 1000) String notes
    ) {
    }

    public record ReassignPayload(
            UUID userId,
            UUID serviceId,
            String condition,
            @Size(max = 1000) String notes
    ) {
    }

    public record RevokePayload(@Size(max = 500) String reason) {
    }

    public record AssignmentDto(
            UUID id,
            String assetName,
            String inventoryNumber,
            String condition,
            String status,
            LocalDate assignedOn,
            LocalDate releasedOn,
            String notes,
            Ref holder,
            Ref service,
            Ref agency,
            String categoryCode,
            String assignedBy,
            UUID orderLineId,
            UUID receptionLineId,
            String orderNumber,
            String requestNumber,
            String receptionNumber,
            Instant createdAt
    ) {
        public static AssignmentDto from(AssignmentEntity a) {
            var holder = a.getUser() == null ? null
                    : new Ref(a.getUser().getId(), a.getUser().getFirstName() + " " + a.getUser().getLastName());
            var service = a.getService() == null ? null : new Ref(a.getService().getId(), a.getService().getName());
            var agency = a.getAgency() == null ? null : new Ref(a.getAgency().getId(), a.getAgency().getName());
            String category = null;
            if (a.getOrderLine() != null) {
                var orderLine = a.getOrderLine();
                if (orderLine.getItem() != null && orderLine.getItem().getCategory() != null) {
                    category = orderLine.getItem().getCategory().getCode();
                } else if (orderLine.getOrder().getRequest().getCategory() != null) {
                    category = orderLine.getOrder().getRequest().getCategory().getCode();
                }
            }
            return new AssignmentDto(a.getId(), a.getAssetName(), a.getInventoryNumber(), a.getCondition(),
                    a.getStatus().name(), a.getAssignedOn(), a.getReleasedOn(), a.getNotes(),
                    holder, service, agency, category,
                    a.getAssignedBy().getFirstName() + " " + a.getAssignedBy().getLastName(),
                    a.getOrderLine() == null ? null : a.getOrderLine().getId(),
                    a.getReceptionLine() == null ? null : a.getReceptionLine().getId(),
                    a.getOrderLine() == null ? null : a.getOrderLine().getOrder().getOrderNumber(),
                    a.getOrderLine() == null ? null : a.getOrderLine().getOrder().getRequest().getRequestNumber(),
                    a.getReceptionLine() == null ? null : a.getReceptionLine().getReception().getReceptionNumber(),
                    a.getCreatedAt());
        }
    }

    public record AssignableLine(
            UUID receptionLineId,
            String orderNumber,
            String designation,
            BigDecimal received,
            BigDecimal assigned,
            BigDecimal remaining,
            String unit,
            String condition
    ) {
    }

    public record SummaryLine(
            UUID receptionLineId,
            BigDecimal received,
            BigDecimal assigned,
            BigDecimal remaining
    ) {
    }

    public record Lifecycle(
            String requestNumber,
            LocalDate requestDate,
            String requestStatus,
            String orderNumber,
            LocalDate orderDate,
            String orderStatus,
            String receptionNumber,
            LocalDate receptionDate,
            List<AssignmentDto> history
    ) {
    }

    public record AssignmentDetail(AssignmentDto assignment, Lifecycle lifecycle) {
    }
}
