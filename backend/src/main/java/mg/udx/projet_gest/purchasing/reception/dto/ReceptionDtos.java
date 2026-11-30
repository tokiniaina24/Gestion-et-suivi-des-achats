package mg.udx.projet_gest.purchasing.reception.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import mg.udx.projet_gest.purchasing.reception.ReceptionEntity;
import mg.udx.projet_gest.purchasing.reception.ReceptionLineEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ReceptionDtos {

    private ReceptionDtos() {
    }

    public record ReceptionLinePayload(
            @NotNull UUID orderLineId,
            @NotNull @DecimalMin("0.01") BigDecimal quantityReceived,
            String condition,
            @Size(max = 500) String observations
    ) {
    }

    public record ReceptionPayload(
            @NotNull LocalDate receptionDate,
            @Size(max = 60) String deliveryNoteNo,
            @Size(max = 2000) String observations,
            @NotEmpty List<@Valid ReceptionLinePayload> lines
    ) {
    }

    public record ReceptionLineDto(
            UUID id,
            UUID orderLineId,
            String designation,
            BigDecimal quantityReceived,
            String unit,
            String condition,
            String observations
    ) {
        public static ReceptionLineDto from(ReceptionLineEntity line) {
            return new ReceptionLineDto(line.getId(), line.getOrderLine().getId(),
                    line.getOrderLine().getDesignation(), line.getQuantityReceived(),
                    line.getOrderLine().getUnit(), line.getCondition(), line.getObservations());
        }
    }

    public record ReceptionDto(
            UUID id,
            String receptionNumber,
            UUID orderId,
            String orderNumber,
            LocalDate date,
            String status,
            String deliveryNoteNo,
            String observations,
            String receivedBy,
            List<ReceptionLineDto> lines,
            Instant createdAt
    ) {
        public static ReceptionDto from(ReceptionEntity reception) {
            return new ReceptionDto(reception.getId(), reception.getReceptionNumber(),
                    reception.getOrder().getId(), reception.getOrder().getOrderNumber(),
                    reception.getReceptionDate(), reception.getStatus().name(),
                    reception.getDeliveryNoteNo(), reception.getObservations(),
                    reception.getReceivedBy().getFirstName() + " " + reception.getReceivedBy().getLastName(),
                    reception.getLines().stream().map(ReceptionLineDto::from).toList(),
                    reception.getCreatedAt());
        }
    }

    public record ProgressLine(
            UUID orderLineId,
            String designation,
            BigDecimal ordered,
            BigDecimal received,
            BigDecimal remaining,
            String unit
    ) {
    }

    public record ReceiptProgress(
            UUID orderId,
            String orderNumber,
            BigDecimal progress,
            boolean complete,
            List<ProgressLine> lines,
            List<ReceptionDto> receptions
    ) {
    }
}
