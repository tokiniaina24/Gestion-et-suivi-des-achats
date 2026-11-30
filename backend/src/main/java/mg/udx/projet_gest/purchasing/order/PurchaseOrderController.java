package mg.udx.projet_gest.purchasing.order;

import jakarta.validation.Valid;
import mg.udx.projet_gest.common.web.PageResponse;
import mg.udx.projet_gest.purchasing.quote.dto.QuoteDtos.OrderDto;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

/** Commandes : liste, cycle de vie et bon de commande (doc 05 §5.9). */
@RestController
@RequestMapping("/api/v1/purchase-orders")
public class PurchaseOrderController {

    private final PurchaseOrderService orderService;

    public PurchaseOrderController(PurchaseOrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public PageResponse<OrderDto> list(@RequestParam(required = false) String q,
                                       @RequestParam(required = false) PurchaseOrderEntity.Status status,
                                       @RequestParam(required = false) UUID supplierId,
                                       @RequestParam(required = false) UUID requestId,
                                       @RequestParam(required = false)
                                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam(required = false)
                                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return orderService.list(new OrderFilter(q, status, supplierId, requestId, from, to), page, size);
    }

    @GetMapping("/{id}")
    public OrderDto get(@PathVariable UUID id) {
        return orderService.get(id);
    }

    @PostMapping("/{id}/send")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE','ADMINISTRATEUR')")
    public OrderDto send(@PathVariable UUID id) {
        return orderService.send(id);
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE','ADMINISTRATEUR')")
    public OrderDto confirm(@PathVariable UUID id) {
        return orderService.confirm(id);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE','ADMINISTRATEUR')")
    public OrderDto cancel(@PathVariable UUID id, @RequestBody(required = false) @Valid CancelPayload payload) {
        return orderService.cancel(id, payload == null ? null : payload.reason());
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE','ADMINISTRATEUR')")
    public OrderDto close(@PathVariable UUID id) {
        return orderService.close(id);
    }

    @GetMapping("/{id}/document")
    public ResponseEntity<byte[]> document(@PathVariable UUID id) {
        OrderDto order = orderService.get(id);
        byte[] pdf = orderService.document(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("bon-de-commande-" + order.orderNumber() + ".pdf", StandardCharsets.UTF_8)
                        .build().toString())
                .body(pdf);
    }

    public record CancelPayload(String reason) {
    }
}
