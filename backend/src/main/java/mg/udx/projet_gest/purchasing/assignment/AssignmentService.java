package mg.udx.projet_gest.purchasing.assignment;

import mg.udx.projet_gest.common.audit.AuditRecorder;
import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import mg.udx.projet_gest.common.web.PageResponse;
import mg.udx.projet_gest.identity.auth.AppUserDetails;
import mg.udx.projet_gest.identity.organization.AgencyRepository;
import mg.udx.projet_gest.identity.organization.OrgServiceRepository;
import mg.udx.projet_gest.identity.user.UserEntity;
import mg.udx.projet_gest.identity.user.UserRepository;
import mg.udx.projet_gest.numbering.NumberingService;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.AssignableLine;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.AssignmentDetail;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.AssignmentDto;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.CreatePayload;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.Lifecycle;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.ReassignPayload;
import mg.udx.projet_gest.purchasing.assignment.dto.AssignmentDtos.SummaryLine;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderEntity;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderLineEntity;
import mg.udx.projet_gest.purchasing.reception.ReceptionEntity;
import mg.udx.projet_gest.purchasing.reception.ReceptionLineEntity;
import mg.udx.projet_gest.purchasing.reception.ReceptionLineRepository;
import mg.udx.projet_gest.purchasing.request.PurchaseRequestEntity;
import mg.udx.projet_gest.security.SecurityUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Inventaire et affectation des biens reçus (FR-F1…FR-F7). */
@Service
public class AssignmentService {

    private static final List<String> CONDITIONS = List.of("NEUF", "BON", "ENDOMMAGE", "DEFECTUEUX");

    private final AssignmentRepository assignments;
    private final ReceptionLineRepository receptionLines;
    private final UserRepository users;
    private final OrgServiceRepository services;
    private final AgencyRepository agencies;
    private final NumberingService numbering;
    private final AuditRecorder audit;

    public AssignmentService(AssignmentRepository assignments,
                             ReceptionLineRepository receptionLines,
                             UserRepository users,
                             OrgServiceRepository services,
                             AgencyRepository agencies,
                             NumberingService numbering,
                             AuditRecorder audit) {
        this.assignments = assignments;
        this.receptionLines = receptionLines;
        this.users = users;
        this.services = services;
        this.agencies = agencies;
        this.numbering = numbering;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<AssignmentDto> list(AssignmentFilter filter, int page, int size) {
        AppUserDetails actor = SecurityUtils.currentUser();
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "assignedOn").and(Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.of(assignments.findAll(filter.toSpecification(actor), pageable), AssignmentDto::from);
    }

    @Transactional(readOnly = true)
    public AssignmentDetail detail(UUID id) {
        AssignmentEntity assignment = requireReadable(id);
        PurchaseOrderLineEntity orderLine = assignment.getOrderLine();
        PurchaseOrderEntity order = orderLine.getOrder();
        PurchaseRequestEntity request = order.getRequest();
        ReceptionEntity reception = assignment.getReceptionLine() == null
                ? null : assignment.getReceptionLine().getReception();

        Lifecycle lifecycle = new Lifecycle(
                request.getRequestNumber(), request.getRequestDate(), request.getStatus().name(),
                order.getOrderNumber(), order.getOrderDate(), order.getStatus().name(),
                reception == null ? null : reception.getReceptionNumber(),
                reception == null ? null : reception.getReceptionDate(),
                assignments.findByInventoryNumberOrderByAssignedOnAscCreatedAtAsc(assignment.getInventoryNumber())
                        .stream().map(AssignmentDto::from).toList());

        return new AssignmentDetail(AssignmentDto.from(assignment), lifecycle);
    }

    /** Lignes de réception encore affectables (biens durables déjà livrés). */
    @Transactional(readOnly = true)
    public List<AssignableLine> assignableLines(String q) {
        List<ReceptionLineEntity> lines = receptionLines.findAssignableLines(
                ReceptionEntity.Status.ANNULEE,
                List.of(PurchaseOrderEntity.Status.LIVREE, PurchaseOrderEntity.Status.LIVREE_PARTIELLEMENT,
                        PurchaseOrderEntity.Status.CLOTUREE));
        if (lines.isEmpty()) {
            return List.of();
        }

        List<UUID> ids = lines.stream().map(ReceptionLineEntity::getId).toList();
        Map<UUID, BigDecimal> assigned = assignedByLine(ids);
        String needle = q == null ? null : q.trim().toLowerCase(Locale.FRANCE);

        List<AssignableLine> result = new ArrayList<>();
        for (ReceptionLineEntity line : lines) {
            BigDecimal received = line.getQuantityReceived();
            BigDecimal done = assigned.getOrDefault(line.getId(), BigDecimal.ZERO);
            BigDecimal remaining = received.subtract(done);
            if (remaining.signum() <= 0) {
                continue;
            }
            String orderNumber = line.getOrderLine().getOrder().getOrderNumber();
            String designation = line.getOrderLine().getDesignation();
            if (needle != null && !needle.isEmpty()
                    && !designation.toLowerCase(Locale.FRANCE).contains(needle)
                    && !orderNumber.toLowerCase(Locale.FRANCE).contains(needle)) {
                continue;
            }
            result.add(new AssignableLine(line.getId(), orderNumber, designation, received, done, remaining,
                    line.getOrderLine().getUnit(), line.getCondition()));
            if (result.size() >= 50) {
                break;
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<SummaryLine> summaryForOrder(UUID orderId) {
        List<ReceptionLineEntity> lines = receptionLines.findByReceptionOrderId(orderId);
        if (lines.isEmpty()) {
            return List.of();
        }
        Map<UUID, BigDecimal> assigned = assignedByLine(lines.stream().map(ReceptionLineEntity::getId).toList());
        return lines.stream()
                .map(line -> {
                    BigDecimal done = assigned.getOrDefault(line.getId(), BigDecimal.ZERO);
                    return new SummaryLine(line.getId(), line.getQuantityReceived(), done,
                            line.getQuantityReceived().subtract(done));
                })
                .toList();
    }

    /** Affecte une unité reçue à un détenteur et/ou un service (FR-F1…FR-F4). */
    @Transactional
    public AssignmentDto create(CreatePayload payload) {
        ReceptionLineEntity line = receptionLines.findById(payload.receptionLineId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Ligne de réception introuvable."));

        ReceptionEntity reception = line.getReception();
        if (reception.getStatus() == ReceptionEntity.Status.ANNULEE) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Impossible d'affecter un bien d'une réception annulée.");
        }
        long already = assignments.countDistinctAssets(line.getId());
        if (BigDecimal.valueOf(already).compareTo(line.getQuantityReceived()) >= 0) {
            throw new ApiException(ErrorCode.CONFLICT,
                    "Toutes les unités reçues sur cette ligne sont déjà inventoriées.");
        }

        AppUserDetails actor = SecurityUtils.currentUser();
        PurchaseOrderLineEntity orderLine = line.getOrderLine();
        PurchaseRequestEntity request = orderLine.getOrder().getRequest();

        AssignmentEntity assignment = new AssignmentEntity();
        assignment.setReceptionLine(line);
        assignment.setOrderLine(orderLine);
        assignment.setAssetName(payload.assetName() == null || payload.assetName().isBlank()
                ? orderLine.getDesignation() : payload.assetName().trim());

        String prefix = orderLine.getItem() != null && orderLine.getItem().getCategory() != null
                ? orderLine.getItem().getCategory().getCode()
                : request.getCategory() != null ? request.getCategory().getCode() : "IMM";
        String number = payload.inventoryNumber() == null || payload.inventoryNumber().isBlank()
                ? numbering.nextInventory(prefix, 3)
                : payload.inventoryNumber().trim().toUpperCase(Locale.FRANCE);
        assignments.findFirstByInventoryNumberAndStatus(number, AssignmentEntity.Status.ACTIVE)
                .ifPresent(existing -> {
                    throw new ApiException(ErrorCode.CONFLICT,
                            "Le numéro d'inventaire " + number + " est déjà attribué à un bien actif.",
                            Map.of("inventoryNumber", "Déjà utilisé"));
                });
        assignment.setInventoryNumber(number);

        UserEntity holder = payload.userId() == null ? null : users.findById(payload.userId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Utilisateur introuvable."));
        assignment.setUser(holder);
        assignment.setService(payload.serviceId() != null
                ? services.findById(payload.serviceId())
                        .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Service introuvable."))
                : holder != null && holder.getService() != null ? holder.getService() : request.getService());
        assignment.setAgency(holder != null && holder.getAgency() != null ? holder.getAgency() : request.getAgency());

        assignment.setAssignedOn(payload.assignedOn() == null ? LocalDate.now() : payload.assignedOn());
        assignment.setAssignedBy(users.getReferenceById(actor.id()));
        assignment.setCondition(validCondition(payload.condition(), line.getCondition()));
        assignment.setStatus(AssignmentEntity.Status.ACTIVE);
        assignment.setNotes(payload.notes());
        assignment.setCreatedAt(Instant.now());

        assignments.save(assignment);
        audit.record("BIEN", assignment.getId(), "ASSIGN", null, "ACTIVE",
                Map.of("inventory", assignment.getInventoryNumber(), "asset", assignment.getAssetName()));
        return AssignmentDto.from(assignment);
    }

    @Transactional
    public AssignmentDto reassign(UUID id, ReassignPayload payload) {
        AssignmentEntity current = requireReadable(id);
        if (current.getStatus() != AssignmentEntity.Status.ACTIVE) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION, "Seul un bien actif peut être réaffecté.");
        }
        LocalDate today = LocalDate.now();
        current.setStatus(AssignmentEntity.Status.REVOQUEE);
        current.setReleasedOn(today);
        current.setUpdatedAt(Instant.now());
        // L'index unique partiel ne tolère qu'un bien ACTIF : on écrit la révocation avant l'insertion.
        assignments.flush();

        AssignmentEntity next = new AssignmentEntity();
        next.setReceptionLine(current.getReceptionLine());
        next.setOrderLine(current.getOrderLine());
        next.setAssetName(current.getAssetName());
        next.setInventoryNumber(current.getInventoryNumber());

        UserEntity holder = payload.userId() == null ? null : users.findById(payload.userId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Utilisateur introuvable."));
        next.setUser(holder);
        next.setService(payload.serviceId() != null
                ? services.findById(payload.serviceId())
                        .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Service introuvable."))
                : holder != null && holder.getService() != null ? holder.getService() : current.getService());
        next.setAgency(holder != null && holder.getAgency() != null ? holder.getAgency() : current.getAgency());
        next.setAssignedOn(today);
        next.setAssignedBy(users.getReferenceById(SecurityUtils.currentUser().id()));
        next.setCondition(validCondition(payload.condition(), current.getCondition()));
        next.setStatus(AssignmentEntity.Status.ACTIVE);
        next.setNotes(payload.notes());
        next.setCreatedAt(Instant.now());
        assignments.save(next);

        audit.record("BIEN", next.getId(), "ASSIGN_REASSIGN", "ACTIVE", "ACTIVE",
                Map.of("inventory", next.getInventoryNumber(), "previous", id.toString()));
        return AssignmentDto.from(next);
    }

    @Transactional
    public AssignmentDto revoke(UUID id, String reason) {
        AssignmentEntity assignment = requireReadable(id);
        if (assignment.getStatus() != AssignmentEntity.Status.ACTIVE) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION, "Ce bien n'est plus affecté.");
        }
        assignment.setStatus(AssignmentEntity.Status.REVOQUEE);
        assignment.setReleasedOn(LocalDate.now());
        assignment.setNotes(reason == null || reason.isBlank()
                ? assignment.getNotes()
                : (assignment.getNotes() == null ? "" : assignment.getNotes() + "\n") + "Retour : " + reason);
        assignment.setUpdatedAt(Instant.now());
        audit.record("BIEN", assignment.getId(), "ASSIGN_REVOKE", "ACTIVE", "REVOQUEE",
                Map.of("inventory", assignment.getInventoryNumber(), "reason", reason == null ? "" : reason));
        return AssignmentDto.from(assignment);
    }

    // ------------------------------------------------------------------- outils

    private AssignmentEntity requireReadable(UUID id) {
        AssignmentEntity assignment = assignments.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Bien introuvable."));
        AppUserDetails actor = SecurityUtils.currentUser();
        List<String> roles = actor.roleCodes();
        boolean global = roles.contains("ADMINISTRATEUR") || roles.contains("GESTIONNAIRE") || roles.contains("AUDITEUR");
        if (global) {
            return assignment;
        }
        boolean sameAgency = actor.agencyId() != null && assignment.getAgency() != null
                && actor.agencyId().equals(assignment.getAgency().getId());
        boolean holder = assignment.getUser() != null && assignment.getUser().getId().equals(actor.id());
        if (sameAgency || holder) {
            return assignment;
        }
        throw new ApiException(ErrorCode.NOT_FOUND, "Bien introuvable.");
    }

    private Map<UUID, BigDecimal> assignedByLine(List<UUID> lineIds) {
        Map<UUID, BigDecimal> assigned = new HashMap<>();
        for (Object[] row : assignments.countDistinctAssetsByLine(lineIds)) {
            assigned.put((UUID) row[0], BigDecimal.valueOf(((Number) row[1]).longValue()));
        }
        return assigned;
    }

    private String validCondition(String requested, String fallback) {
        String condition = requested == null || requested.isBlank() ? fallback : requested.toUpperCase(Locale.FRANCE);
        if (!CONDITIONS.contains(condition)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "État de bien inconnu : " + requested);
        }
        return condition;
    }
}
