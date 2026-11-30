package mg.udx.projet_gest.export;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/** Export CSV — doc 05 §5.13. */
@RestController
@RequestMapping("/api/v1/exports")
public class ExportController {

    private final ExportService exportService;

    public ExportController(ExportService exportService) {
        this.exportService = exportService;
    }

    @GetMapping("/{kind}.csv")
    public ResponseEntity<byte[]> csv(@PathVariable String kind) {
        ExportService.Kind resolved;
        try {
            resolved = ExportService.Kind.valueOf(kind.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new mg.udx.projet_gest.common.error.ApiException(
                    mg.udx.projet_gest.common.error.ErrorCode.VALIDATION_ERROR,
                    "Type d'export inconnu : " + kind + " (requests, orders, assets).");
        }
        byte[] content = exportService.csv(resolved).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("export-" + kind.toLowerCase(java.util.Locale.ROOT) + ".csv", StandardCharsets.UTF_8)
                        .build().toString())
                .body(content);
    }
}
