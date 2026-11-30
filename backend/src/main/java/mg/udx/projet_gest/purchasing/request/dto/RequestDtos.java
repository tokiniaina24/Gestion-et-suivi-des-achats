package mg.udx.projet_gest.purchasing.request.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import mg.udx.projet_gest.catalog.category.CategoryEntity;
import mg.udx.projet_gest.identity.organization.AgencyEntity;
import mg.udx.projet_gest.identity.organization.ServiceEntity;
import mg.udx.projet_gest.identity.user.UserEntity;
import mg.udx.projet_gest.purchasing.request.Priority;
import mg.udx.projet_gest.purchasing.request.PurchaseRequestEntity;
import mg.udx.projet_gest.purchasing.request.PurchaseRequestLineEntity;
import mg.udx.projet_gest.purchasing.request.RequestStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class RequestDtos {

    private RequestDtos() {
    }

    public record LinePayload(
            UUID itemId,
            @NotBlank @Size(max = 200) String designation,
            @NotNull @DecimalMin(value = "0.01") BigDecimal quantity,
            @Size(max = 20) String unit,
            @Size(max = 500) String characteristics,
            @DecimalMin(value = "0") BigDecimal estimatedPrice
    ) {
    }

    public record RequestPayload(
            @NotBlank @Size(max = 200) String subject,
            @NotBlank @Size(min = 20, max = 4000) String justification,
            UUID categoryId,
            UUID agencyId,
            UUID serviceId,
            @NotNull Priority priority,
            @NotNull @DecimalMin(value = "0") BigDecimal estimatedBudget,
            @NotEmpty @Size(max = 50) List<@Valid LinePayload> lines
    ) {
    }

    public record Ref(UUID id, String code, String name) {
        public static Ref of(AgencyEntity entity) {
            return entity == null ? null : new Ref(entity.getId(), entity.getCode(), entity.getName());
        }

        public static Ref of(ServiceEntity entity) {
            return entity == null ? null : new Ref(entity.getId(), entity.getCode(), entity.getName());
        }

        public static Ref of(CategoryEntity entity) {
            return entity == null ? null : new Ref(entity.getId(), entity.getCode(), entity.getLabel());
        }
    }

    public record UserRef(UUID id, String firstName, String lastName) {
        public static UserRef of(UserEntity entity) {
            return entity == null ? null : new UserRef(entity.getId(), entity.getFirstName(), entity.getLastName());
        }
    }

    public record LineDto(
            UUID id,
            int lineNo,
            UUID itemId,
            String designation,
            BigDecimal quantity,
            String unit,
            String characteristics,
            BigDecimal estimatedPrice,
            BigDecimal estimatedTotal
    ) {
        public static LineDto from(PurchaseRequestLineEntity line) {
            return new LineDto(line.getId(), line.getLineNo(),
                    line.getItem() == null ? null : line.getItem().getId(),
                    line.getDesignation(), line.getQuantity(), line.getUnit(),
                    line.getCharacteristics(), line.getEstimatedPrice(), line.estimatedTotal());
        }
    }

    public record RequestSummary(
            UUID id,
            String requestNumber,
            String subject,
            RequestStatus status,
            Priority priority,
            BigDecimal estimatedBudget,
            LocalDate requestDate,
            UserRef requester,
            Ref agency,
            Ref service,
            Ref category
    ) {
        public static RequestSummary from(PurchaseRequestEntity entity) {
            return new RequestSummary(entity.getId(), entity.getRequestNumber(), entity.getSubject(),
                    entity.getStatus(), entity.getPriority(), entity.getEstimatedBudget(), entity.getRequestDate(),
                    UserRef.of(entity.getRequester()), Ref.of(entity.getAgency()),
                    Ref.of(entity.getService()), Ref.of(entity.getCategory()));
        }
    }

    public record RequestDetail(
            UUID id,
            String requestNumber,
            RequestStatus status,
            Priority priority,
            String subject,
            String justification,
            BigDecimal estimatedBudget,
            BigDecimal linesTotal,
            LocalDate requestDate,
            Instant submittedAt,
            Instant createdAt,
            String rejectionReason,
            long version,
            UserRef requester,
            Ref agency,
            Ref service,
            Ref category,
            List<LineDto> lines
    ) {
        public static RequestDetail from(PurchaseRequestEntity entity) {
            BigDecimal total = entity.getLines().stream()
                    .map(PurchaseRequestLineEntity::estimatedTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return new RequestDetail(entity.getId(), entity.getRequestNumber(), entity.getStatus(),
                    entity.getPriority(), entity.getSubject(), entity.getJustification(),
                    entity.getEstimatedBudget(), total, entity.getRequestDate(),
                    entity.getSubmittedAt(), entity.getCreatedAt(), entity.getRejectionReason(),
                    entity.getVersion(), UserRef.of(entity.getRequester()), Ref.of(entity.getAgency()),
                    Ref.of(entity.getService()), Ref.of(entity.getCategory()),
                    entity.getLines().stream().map(LineDto::from).toList());
        }
    }
}
