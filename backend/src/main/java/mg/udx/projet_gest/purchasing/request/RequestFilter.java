package mg.udx.projet_gest.purchasing.request;

import jakarta.persistence.criteria.Predicate;
import mg.udx.projet_gest.identity.auth.AppUserDetails;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Filtres de liste + application du périmètre de lecture (doc 03 §3.2) :
 * administrateur/gestionnaire/auditeur voient tout, un demandeur ses demandes,
 * un responsable celles de son agence.
 */
public record RequestFilter(
        String q,
        RequestStatus status,
        UUID requesterId,
        UUID agencyId,
        UUID serviceId,
        UUID categoryId,
        LocalDate from,
        LocalDate to,
        BigDecimal minAmount,
        BigDecimal maxAmount,
        Priority priority,
        UUID supplierId
) {

    public Specification<PurchaseRequestEntity> toSpecification(AppUserDetails actor) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isNull(root.get("deletedAt")));

            List<String> roles = actor.roleCodes();
            boolean global = roles.contains("ADMINISTRATEUR") || roles.contains("GESTIONNAIRE") || roles.contains("AUDITEUR");
            if (!global) {
                if (roles.contains("RESPONSABLE") && actor.agencyId() != null) {
                    predicates.add(cb.equal(root.get("agency").get("id"), actor.agencyId()));
                } else {
                    predicates.add(cb.equal(root.get("requester").get("id"), actor.id()));
                }
            }

            if (requesterId != null) {
                predicates.add(cb.equal(root.get("requester").get("id"), requesterId));
            }
            if (agencyId != null) {
                predicates.add(cb.equal(root.get("agency").get("id"), agencyId));
            }
            if (serviceId != null) {
                predicates.add(cb.equal(root.get("service").get("id"), serviceId));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("requestDate"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("requestDate"), to));
            }
            if (minAmount != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("estimatedBudget"), minAmount));
            }
            if (maxAmount != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("estimatedBudget"), maxAmount));
            }
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("subject")), like),
                        cb.like(cb.lower(root.get("requestNumber")), like)));
            }
            if (supplierId != null) {
                var subquery = query.subquery(UUID.class);
                var order = subquery.from(mg.udx.projet_gest.purchasing.order.PurchaseOrderEntity.class);
                subquery.select(order.get("request").get("id"))
                        .where(cb.equal(order.get("supplier").get("id"), supplierId));
                predicates.add(root.get("id").in(subquery));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
