package mg.udx.projet_gest.purchasing.request;

import mg.udx.projet_gest.catalog.category.CategoryRepository;
import mg.udx.projet_gest.catalog.item.ItemRepository;
import mg.udx.projet_gest.common.audit.AuditRecorder;
import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import mg.udx.projet_gest.common.web.PageResponse;
import mg.udx.projet_gest.identity.auth.AppUserDetails;
import mg.udx.projet_gest.identity.organization.AgencyRepository;
import mg.udx.projet_gest.identity.organization.OrgServiceRepository;
import mg.udx.projet_gest.identity.user.UserRepository;
import mg.udx.projet_gest.numbering.NumberingService;
import mg.udx.projet_gest.purchasing.approval.ApprovalEntity;
import mg.udx.projet_gest.purchasing.approval.ApprovalRepository;
import mg.udx.projet_gest.purchasing.request.dto.RequestDtos.LineDto;
import mg.udx.projet_gest.purchasing.request.dto.RequestDtos.LinePayload;
import mg.udx.projet_gest.purchasing.request.dto.RequestDtos.RequestDetail;
import mg.udx.projet_gest.purchasing.request.dto.RequestDtos.RequestPayload;
import mg.udx.projet_gest.purchasing.request.dto.RequestDtos.RequestSummary;
import mg.udx.projet_gest.security.SecurityUtils;
import mg.udx.projet_gest.settings.SettingsService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class PurchaseRequestService {

    private final PurchaseRequestRepository requests;
    private final UserRepository users;
    private final AgencyRepository agencies;
    private final OrgServiceRepository services;
    private final CategoryRepository categories;
    private final ItemRepository items;
    private final ApprovalRepository approvals;
    private final NumberingService numbering;
    private final AuditRecorder audit;
    private final SettingsService settings;
    private final mg.udx.projet_gest.notification.NotificationService notifications;

    public PurchaseRequestService(PurchaseRequestRepository requests,
                                  UserRepository users,
                                  AgencyRepository agencies,
                                  OrgServiceRepository services,
                                  CategoryRepository categories,
                                  ItemRepository items,
                                  ApprovalRepository approvals,
                                  NumberingService numbering,
                                  AuditRecorder audit,
                                  SettingsService settings,
                                  mg.udx.projet_gest.notification.NotificationService notifications) {
        this.requests = requests;
        this.users = users;
        this.agencies = agencies;
        this.services = services;
        this.categories = categories;
        this.items = items;
        this.approvals = approvals;
        this.numbering = numbering;
        this.audit = audit;
        this.settings = settings;
        this.notifications = notifications;
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public PageResponse<RequestSummary> list(RequestFilter filter, int page, int size) {
        AppUserDetails actor = SecurityUtils.currentUser();
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "requestDate").and(Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.of(requests.findAll(filter.toSpecification(actor), pageable), RequestSummary::from);
    }

    @Transactional(readOnly = true)
    public RequestDetail get(UUID id) {
        PurchaseRequestEntity entity = require(id);
        assertCanRead(entity, SecurityUtils.currentUser());
        return RequestDetail.from(entity);
    }

    // ------------------------------------------------------------------ écriture

    @Transactional
    public RequestDetail create(RequestPayload payload) {
        AppUserDetails actor = SecurityUtils.currentUser();
        PurchaseRequestEntity entity = new PurchaseRequestEntity();
        entity.setRequester(users.findById(actor.id())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Utilisateur introuvable.")));
        entity.setCreatedBy(entity.getRequester());
        entity.setStatus(RequestStatus.BROUILLON);
        entity.setRequestDate(LocalDate.now());
        entity.setCreatedAt(Instant.now());
        apply(entity, payload);
        requests.save(entity);

        audit.record("DEMANDE", entity.getId(), "CREATE", null, "BROUILLON",
                Map.of("subject", entity.getSubject(), "budget", entity.getEstimatedBudget()));

        return RequestDetail.from(entity);
    }

    @Transactional
    public RequestDetail update(UUID id, RequestPayload payload) {
        PurchaseRequestEntity entity = require(id);
        AppUserDetails actor = SecurityUtils.currentUser();

        if (!entity.getStatus().isDraft()) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Seule une demande au statut brouillon peut être modifiée.");
        }
        if (!entity.getRequester().getId().equals(actor.id()) && !actor.roleCodes().contains("ADMINISTRATEUR")) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Seul l'auteur peut modifier cette demande.");
        }

        // Supprimer les anciennes lignes AVANT d'insérer les nouvelles : sinon
        // Hibernate insère d'abord et viole l'unicité (request_id, line_no).
        entity.getLines().clear();
        requests.saveAndFlush(entity);

        apply(entity, payload);
        entity.setUpdatedAt(Instant.now());
        audit.record("DEMANDE", entity.getId(), "UPDATE", "BROUILLON", "BROUILLON",
                Map.of("subject", entity.getSubject(), "budget", entity.getEstimatedBudget()));
        return RequestDetail.from(entity);
    }

    @Transactional
    public void delete(UUID id) {
        PurchaseRequestEntity entity = require(id);
        AppUserDetails actor = SecurityUtils.currentUser();
        if (!entity.getStatus().isDraft()) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Une demande soumise ne peut pas être supprimée.");
        }
        if (!entity.getRequester().getId().equals(actor.id()) && !actor.roleCodes().contains("ADMINISTRATEUR")) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Seul l'auteur peut supprimer cette demande.");
        }
        audit.record("DEMANDE", entity.getId(), "DELETE", "BROUILLON", null,
                Map.of("subject", entity.getSubject()));
        requests.delete(entity);
    }

    /** Soumission : numéro métier, passage en attente de validation, niveaux créés. */
    @Transactional
    public RequestDetail submit(UUID id) {
        PurchaseRequestEntity entity = require(id);
        AppUserDetails actor = SecurityUtils.currentUser();

        if (entity.getStatus() != RequestStatus.BROUILLON) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Cette demande n'est plus au statut brouillon.");
        }
        if (!entity.getRequester().getId().equals(actor.id()) && !actor.roleCodes().contains("ADMINISTRATEUR")) {
            throw new ApiException(ErrorCode.ACCESS_DENIED, "Seul l'auteur peut soumettre cette demande.");
        }

        List<PurchaseRequestLineEntity> lines = entity.getLines();
        if (lines.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Une demande doit contenir au moins une ligne.",
                    Map.of("lines", "Au moins une ligne"));
        }
        if (entity.getJustification() == null || entity.getJustification().trim().length() < 20) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "La justification doit contenir au moins 20 caractères.",
                    Map.of("justification", "20 caractères minimum"));
        }

        Instant now = Instant.now();
        String number = numbering.next(NumberingService.DocumentType.DEMANDE, now.atZone(java.time.ZoneId.systemDefault()).getYear());
        entity.setRequestNumber(number);
        entity.setSubmittedAt(now);
        entity.setStatus(RequestStatus.EN_ATTENTE_VALIDATION);

        int levels = workflowLevels(entity.getEstimatedBudget());
        for (int level = 1; level <= levels; level++) {
            ApprovalEntity approval = new ApprovalEntity();
            approval.setRequest(entity);
            approval.setLevel(level);
            approval.setDecision(ApprovalEntity.Decision.EN_ATTENTE);
            approval.setCreatedAt(now);
            approvals.save(approval);
        }

        audit.record("DEMANDE", entity.getId(), "SUBMIT", "BROUILLON", "EN_ATTENTE_VALIDATION",
                Map.of("number", number, "levels", levels, "budget", entity.getEstimatedBudget()));

        notifications.notifyRole("RESPONSABLE", entity.getAgency() == null ? null : entity.getAgency().getId(),
                "DEMANDE_SOUMISE", "Demande à valider : " + number,
                entity.getSubject() + " — " + entity.getRequester().getFirstName() + " "
                        + entity.getRequester().getLastName(),
                "/demandes/" + entity.getId());

        return RequestDetail.from(entity);
    }

    // ------------------------------------------------------------------- outils

    private mg.udx.projet_gest.identity.organization.AgencyEntity currentUserAgency() {
        var actor = SecurityUtils.currentUser();
        return actor.agencyId() == null ? null : agencies.findById(actor.agencyId()).orElse(null);
    }

    private mg.udx.projet_gest.identity.organization.ServiceEntity currentUserService() {
        var actor = SecurityUtils.currentUser();
        return users.findByIdAndDeletedAtIsNull(actor.id())
                .map(user -> user.getService())
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public PurchaseRequestEntity require(UUID id) {
        return requests.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Demande introuvable."));
    }

    private void assertCanRead(PurchaseRequestEntity entity, AppUserDetails actor) {
        List<String> roles = actor.roleCodes();
        if (roles.contains("ADMINISTRATEUR") || roles.contains("GESTIONNAIRE") || roles.contains("AUDITEUR")) {
            return;
        }
        if (roles.contains("DEMANDEUR") && entity.getRequester().getId().equals(actor.id())) {
            return;
        }
        if (roles.contains("RESPONSABLE")
                && (actor.agencyId() == null
                    || (entity.getAgency() != null && actor.agencyId().equals(entity.getAgency().getId())))) {
            return;
        }
        // On ne révèle pas l'existence d'une demande hors périmètre.
        throw new ApiException(ErrorCode.NOT_FOUND, "Demande introuvable.");
    }

    private void apply(PurchaseRequestEntity entity, RequestPayload payload) {
        entity.setSubject(payload.subject().trim());
        entity.setJustification(payload.justification().trim());
        entity.setPriority(payload.priority());

        // Agence et service par défaut : ceux du demandeur, pour que le périmètre
        // du responsable (agence) couvre bien la demande dès sa création.
        if (payload.agencyId() != null) {
            entity.setAgency(agencies.findById(payload.agencyId())
                    .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Agence introuvable.")));
        } else if (entity.getAgency() == null) {
            entity.setAgency(currentUserAgency());
        }
        if (payload.serviceId() != null) {
            entity.setService(services.findById(payload.serviceId())
                    .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Service introuvable.")));
        } else if (entity.getService() == null) {
            entity.setService(currentUserService());
        }
        entity.setCategory(payload.categoryId() == null ? null : categories.findByIdAndDeletedAtIsNull(payload.categoryId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Catégorie introuvable.")));

        List<PurchaseRequestLineEntity> lines = new ArrayList<>();
        int index = 1;
        BigDecimal total = BigDecimal.ZERO;
        for (LinePayload line : payload.lines()) {
            PurchaseRequestLineEntity lineEntity = new PurchaseRequestLineEntity();
            lineEntity.setLineNo(index++);
            lineEntity.setDesignation(line.designation().trim());
            lineEntity.setQuantity(line.quantity());
            lineEntity.setUnit(line.unit() == null || line.unit().isBlank() ? "UNITE" : line.unit());
            lineEntity.setCharacteristics(line.characteristics());
            lineEntity.setEstimatedPrice(line.estimatedPrice());
            if (line.itemId() != null) {
                lineEntity.setItem(items.findByIdAndDeletedAtIsNull(line.itemId())
                        .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Article introuvable.")));
            }
            total = total.add(lineEntity.estimatedTotal());
            lines.add(lineEntity);
        }
        entity.replaceLines(lines);

        if (payload.estimatedBudget().compareTo(total) < 0) {
            Map<String, String> fields = new LinkedHashMap<>();
            fields.put("estimatedBudget", "Minimum " + total.toPlainString());
            throw new ApiException(ErrorCode.BUDGET_EXCEEDED,
                    "Le budget estimatif est inférieur à la somme des lignes (" + total.toPlainString() + ").",
                    fields);
        }
        entity.setEstimatedBudget(payload.estimatedBudget());
    }

    private int workflowLevels(BigDecimal amount) {
        return settings.workflowLevels(amount);
    }
}
