package mg.udx.projet_gest.document;

import mg.udx.projet_gest.common.audit.AuditRecorder;
import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import mg.udx.projet_gest.document.dto.DocumentDtos.DocumentDto;
import mg.udx.projet_gest.identity.auth.AppUserDetails;
import mg.udx.projet_gest.identity.user.UserRepository;
import mg.udx.projet_gest.purchasing.assignment.AssignmentService;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderService;
import mg.udx.projet_gest.purchasing.quote.QuoteRepository;
import mg.udx.projet_gest.purchasing.reception.ReceptionService;
import mg.udx.projet_gest.purchasing.request.PurchaseRequestService;
import mg.udx.projet_gest.security.SecurityUtils;
import mg.udx.projet_gest.settings.SettingsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Pièces jointes : upload, liste, téléchargement, suppression logique (FR-DOC1…FR-DOC3). */
@Service
public class DocumentService {

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "application/pdf",
            "image/jpeg",
            "image/png",
            "image/webp",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "text/csv");

    private final DocumentRepository documents;
    private final StoragePort storage;
    private final UserRepository users;
    private final PurchaseRequestService requestService;
    private final PurchaseOrderService orderService;
    private final QuoteRepository quotes;
    private final ReceptionService receptionService;
    private final AssignmentService assignmentService;
    private final AuditRecorder audit;
    private final SettingsService settings;

    public DocumentService(DocumentRepository documents,
                           StoragePort storage,
                           UserRepository users,
                           PurchaseRequestService requestService,
                           PurchaseOrderService orderService,
                           QuoteRepository quotes,
                           ReceptionService receptionService,
                           AssignmentService assignmentService,
                           AuditRecorder audit,
                           SettingsService settings) {
        this.documents = documents;
        this.storage = storage;
        this.users = users;
        this.requestService = requestService;
        this.orderService = orderService;
        this.quotes = quotes;
        this.receptionService = receptionService;
        this.assignmentService = assignmentService;
        this.audit = audit;
        this.settings = settings;
    }

    @Transactional(readOnly = true)
    public List<DocumentDto> list(DocumentEntity.EntityType entityType, UUID entityId) {
        assertEntityAccessible(entityType, entityId);
        return documents.findByEntityTypeAndEntityIdAndDeletedAtIsNullOrderByCreatedAtDesc(entityType, entityId)
                .stream().map(DocumentDto::from).toList();
    }

    @Transactional
    public DocumentDto upload(DocumentEntity.EntityType entityType,
                              UUID entityId,
                              DocumentEntity.DocType docType,
                              MultipartFile file) {
        assertEntityAccessible(entityType, entityId);

        if (file == null || file.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Aucun fichier fourni.");
        }
        long maxSize = settings.maxDocumentSizeBytes();
        if (file.getSize() > maxSize) {
            throw new ApiException(ErrorCode.FILE_TOO_LARGE,
                    "Le fichier dépasse la taille maximale de " + (maxSize / (1024 * 1024)) + " Mo.");
        }
        String mime = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED_TYPES.contains(mime)) {
            throw new ApiException(ErrorCode.UNSUPPORTED_FILE_TYPE,
                    "Type de fichier non autorisé : " + (mime.isBlank() ? "inconnu" : mime));
        }

        String originalName = file.getOriginalFilename() == null ? "document" : file.getOriginalFilename();
        String extension = originalName.contains(".")
                ? originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)
                : null;

        String checksum;
        String storageKey;
        try (InputStream raw = file.getInputStream()) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            DigestInputStream stream = new DigestInputStream(raw, digest);
            storageKey = storage.store(stream, extension);
            checksum = HexFormat.of().formatHex(digest.digest());
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("Enregistrement du document impossible", e);
        }

        AppUserDetails actor = SecurityUtils.currentUser();
        DocumentEntity entity = new DocumentEntity();
        entity.setEntityType(entityType);
        entity.setEntityId(entityId);
        entity.setDocType(docType);
        entity.setOriginalName(originalName);
        entity.setMimeType(mime);
        entity.setSizeBytes(file.getSize());
        entity.setStorageKey(storageKey);
        entity.setChecksum(checksum);
        entity.setUploadedBy(users.getReferenceById(actor.id()));
        entity.setCreatedAt(Instant.now());
        documents.save(entity);

        audit.record(entityType.name(), entityId, "DOCUMENT_UPLOAD", null, null,
                Map.of("document", originalName, "type", docType.name()));
        return DocumentDto.from(entity);
    }

    @Transactional(readOnly = true)
    public DocumentEntity requireReadable(UUID id) {
        DocumentEntity document = documents.findById(id)
                .filter(candidate -> candidate.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Document introuvable."));
        assertEntityAccessible(document.getEntityType(), document.getEntityId());
        return document;
    }

    public InputStream content(DocumentEntity document) {
        return storage.read(document.getStorageKey());
    }

    @Transactional
    public void delete(UUID id) {
        DocumentEntity document = requireReadable(id);
        AppUserDetails actor = SecurityUtils.currentUser();
        boolean author = document.getUploadedBy() != null && document.getUploadedBy().getId().equals(actor.id());
        boolean admin = actor.roleCodes().contains("ADMINISTRATEUR");
        if (!author && !admin) {
            throw new ApiException(ErrorCode.ACCESS_DENIED,
                    "Seul l'auteur du dépôt ou un administrateur peut supprimer ce document.");
        }
        document.setDeletedAt(Instant.now());
        storage.delete(document.getStorageKey());
        audit.record(document.getEntityType().name(), document.getEntityId(), "DOCUMENT_DELETE", null, null,
                Map.of("document", document.getOriginalName()));
    }

    // ------------------------------------------------------------------- outils

    /** Le document hérite des droits de l'entité à laquelle il est rattaché. */
    private void assertEntityAccessible(DocumentEntity.EntityType entityType, UUID entityId) {
        switch (entityType) {
            case DEMANDE -> requestService.get(entityId);
            case COMMANDE -> orderService.requireReadable(entityId);
            case RECEPTION -> receptionService.get(entityId);
            case AFFECTATION -> assignmentService.detail(entityId);
            case DEVIS -> quotes.findById(entityId).ifPresentOrElse(
                    quote -> requestService.get(quote.getRequest().getId()),
                    () -> {
                        throw new ApiException(ErrorCode.NOT_FOUND, "Devis introuvable.");
                    });
        }
    }
}
