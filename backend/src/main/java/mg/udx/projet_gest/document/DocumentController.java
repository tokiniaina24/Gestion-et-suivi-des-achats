package mg.udx.projet_gest.document;

import mg.udx.projet_gest.document.dto.DocumentDtos.DocumentDto;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** Pièces jointes — doc 05 §5.12. */
@RestController
@RequestMapping("/api/v1/documents")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @GetMapping
    public List<DocumentDto> list(@RequestParam DocumentEntity.EntityType entityType,
                                  @RequestParam UUID entityId) {
        return documentService.list(entityType, entityId);
    }

    @GetMapping("/{id}")
    public DocumentDto get(@PathVariable UUID id) {
        return DocumentDto.from(documentService.requireReadable(id));
    }

    @GetMapping("/{id}/content")
    public ResponseEntity<InputStreamResource> content(@PathVariable UUID id) {
        DocumentEntity document = documentService.requireReadable(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(document.getMimeType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(document.getOriginalName(), StandardCharsets.UTF_8)
                        .build().toString())
                .body(new InputStreamResource(documentService.content(document)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentDto upload(@RequestParam DocumentEntity.EntityType entityType,
                              @RequestParam UUID entityId,
                              @RequestParam DocumentEntity.DocType docType,
                              @RequestParam("file") MultipartFile file) {
        return documentService.upload(entityType, entityId, docType, file);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        documentService.delete(id);
    }
}
