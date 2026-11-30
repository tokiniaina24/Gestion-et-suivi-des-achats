package mg.udx.projet_gest.purchasing.order;

import jakarta.persistence.criteria.Predicate;
import mg.udx.projet_gest.identity.auth.AppUserDetails;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Filtres et périmètre de lecture des commandes (doc 03 §3.2). */
public record OrderFilter(
        String q,
        PurchaseOrderEntity.Status status,
        UUID supplierId,
        UUID requestId,
        LocalDate from,
        LocalDate to
) {

    public Specification<PurchaseOrderEntity> toSpecification(AppUserDetails actor) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            List<String> roles = actor.roleCodes();
            boolean global = roles.contains("ADMINISTRATEUR") || roles.contains("GESTIONNAIRE") || roles.contains("AUDITEUR");
            if (!global) {
                if (roles.contains("RESPONSABLE") && actor.agencyId() != null) {
                    predicates.add(cb.equal(root.get("request").get("agency").get("id"), actor.agencyId()));
                } else {
                    predicates.add(cb.equal(root.get("request").get("requester").get("id"), actor.id()));
                }
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (supplierId != null) {
                predicates.add(cb.equal(root.get("supplier").get("id"), supplierId));
            }
            if (requestId != null) {
                predicates.add(cb.equal(root.get("request").get("id"), requestId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("orderDate"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("orderDate"), to));
            }
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("orderNumber")), like),
                        cb.like(cb.lower(root.get("supplier").get("companyName")), like),
                        cb.like(cb.lower(root.get("request").get("requestNumber")), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
