package mg.udx.projet_gest.document.dto;

import mg.udx.projet_gest.document.DocumentEntity;

import java.time.Instant;
import java.util.UUID;

public final class DocumentDtos {

    private DocumentDtos() {
    }

    public record DocumentDto(
            UUID id,
            String entityType,
            UUID entityId,
            String docType,
            String originalName,
            String mimeType,
            long sizeBytes,
            String uploadedBy,
            Instant createdAt
    ) {
        public static DocumentDto from(DocumentEntity document) {
            return new DocumentDto(
                    document.getId(),
                    document.getEntityType().name(),
                    document.getEntityId(),
                    document.getDocType().name(),
                    document.getOriginalName(),
                    document.getMimeType(),
                    document.getSizeBytes(),
                    document.getUploadedBy() == null ? null
                            : document.getUploadedBy().getFirstName() + " " + document.getUploadedBy().getLastName(),
                    document.getCreatedAt());
        }
    }
}
