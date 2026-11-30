package mg.udx.projet_gest.purchasing.reception;

import jakarta.validation.Valid;
import mg.udx.projet_gest.purchasing.reception.dto.ReceptionDtos.ReceiptProgress;
import mg.udx.projet_gest.purchasing.reception.dto.ReceptionDtos.ReceptionDto;
import mg.udx.projet_gest.purchasing.reception.dto.ReceptionDtos.ReceptionPayload;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** Réceptions et procès-verbaux — doc 05 §5.10. */
@RestController
@RequestMapping("/api/v1")
public class ReceptionController {

    private final ReceptionService receptionService;

    public ReceptionController(ReceptionService receptionService) {
        this.receptionService = receptionService;
    }

    @GetMapping("/purchase-orders/{orderId}/receptions")
    public List<ReceptionDto> list(@PathVariable UUID orderId) {
        return receptionService.list(orderId);
    }

    @GetMapping("/purchase-orders/{orderId}/receipt-progress")
    public ReceiptProgress progress(@PathVariable UUID orderId) {
        return receptionService.progress(orderId);
    }

    @PostMapping("/purchase-orders/{orderId}/receptions")
    @PreAuthorize("hasAnyRole('GESTIONNAIRE','ADMINISTRATEUR')")
    @ResponseStatus(HttpStatus.CREATED)
    public ReceptionDto create(@PathVariable UUID orderId, @Valid @RequestBody ReceptionPayload payload) {
        return receptionService.create(orderId, payload);
    }

    @GetMapping("/receptions/{id}")
    public ReceptionDto get(@PathVariable UUID id) {
        return receptionService.get(id);
    }

    @GetMapping("/receptions/{id}/document")
    public ResponseEntity<byte[]> document(@PathVariable UUID id) {
        ReceptionDto reception = receptionService.get(id);
        byte[] pdf = receptionService.document(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("pv-reception-" + reception.receptionNumber() + ".pdf", StandardCharsets.UTF_8)
                        .build().toString())
                .body(pdf);
    }
}
