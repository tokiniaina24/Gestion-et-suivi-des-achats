package mg.udx.projet_gest.purchasing.quote.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderEntity;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderLineEntity;
import mg.udx.projet_gest.purchasing.quote.QuoteEntity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class QuoteDtos {

    private QuoteDtos() {
    }

    public record QuotePayload(
            @NotNull UUID supplierId,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @Min(0) int leadTimeDays,
            LocalDate receivedOn,
            LocalDate validUntil,
            @Size(max = 1000) String comment
    ) {
    }

    public record SupplierRef(UUID id, String companyName) {
        public static SupplierRef of(QuoteEntity quote) {
            return new SupplierRef(quote.getSupplier().getId(), quote.getSupplier().getCompanyName());
        }
    }

    public record QuoteDto(
            UUID id,
            SupplierRef supplier,
            BigDecimal amount,
            int leadTimeDays,
            LocalDate receivedOn,
            LocalDate validUntil,
            String status,
            String comment
    ) {
        public static QuoteDto from(QuoteEntity quote) {
            return new QuoteDto(quote.getId(), SupplierRef.of(quote), quote.getAmount(),
                    quote.getLeadTimeDays(), quote.getReceivedOn(), quote.getValidUntil(),
                    quote.getStatus().name(), quote.getComment());
        }
    }

    public record ComparisonLine(
            UUID id,
            SupplierRef supplier,
            BigDecimal amount,
            int leadTimeDays,
            String status,
            BigDecimal diffToLowest,
            int diffToShortestLeadTime,
            BigDecimal budgetGap,
            boolean withinBudget
    ) {
    }

    public record Comparison(
            UUID requestId,
            BigDecimal estimatedBudget,
            BigDecimal lowestAmount,
            Integer shortestLeadTime,
            List<ComparisonLine> quotes
    ) {
    }

    public record OrderLineDto(
            UUID id,
            int lineNo,
            String designation,
            BigDecimal quantity,
            String unit,
            BigDecimal unitPrice,
            BigDecimal lineAmount,
            BigDecimal receivedQuantity,
            BigDecimal remainingQuantity
    ) {
        public static OrderLineDto from(PurchaseOrderLineEntity line, BigDecimal received) {
            BigDecimal done = received == null ? BigDecimal.ZERO : received;
            return new OrderLineDto(line.getId(), line.getLineNo(), line.getDesignation(),
                    line.getQuantity(), line.getUnit(), line.getUnitPrice(), line.getLineAmount(),
                    done, line.getQuantity().subtract(done));
        }
    }

    public record ReceiptRef(UUID id, String receptionNumber, LocalDate date, String status) {
    }

    public record OrderDto(
            UUID id,
            String orderNumber,
            String status,
            LocalDate orderDate,
            LocalDate expectedDelivery,
            BigDecimal totalAmount,
            UUID requestId,
            String requestNumber,
            UUID quoteId,
            SupplierRef supplier,
            List<OrderLineDto> lines,
            BigDecimal receiptProgress,
            List<ReceiptRef> receptions,
            Instant createdAt
    ) {
        public static OrderDto from(PurchaseOrderEntity order) {
            return from(order, Map.of(), List.of());
        }

        public static OrderDto from(PurchaseOrderEntity order,
                                    Map<UUID, BigDecimal> received,
                                    List<ReceiptRef> receptions) {
            BigDecimal ordered = order.getLines().stream()
                    .map(PurchaseOrderLineEntity::getQuantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal done = order.getLines().stream()
                    .map(line -> received.getOrDefault(line.getId(), BigDecimal.ZERO).min(line.getQuantity()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal progress = ordered.signum() == 0
                    ? BigDecimal.ZERO
                    : done.divide(ordered, 3, RoundingMode.HALF_UP);

            return new OrderDto(order.getId(), order.getOrderNumber(), order.getStatus().name(),
                    order.getOrderDate(), order.getExpectedDelivery(), order.getTotalAmount(),
                    order.getRequest().getId(), order.getRequest().getRequestNumber(),
                    order.getQuote().getId(),
                    new SupplierRef(order.getSupplier().getId(), order.getSupplier().getCompanyName()),
                    order.getLines().stream()
                            .map(line -> OrderLineDto.from(line, received.get(line.getId())))
                            .toList(),
                    progress, receptions, order.getCreatedAt());
        }
    }
}
