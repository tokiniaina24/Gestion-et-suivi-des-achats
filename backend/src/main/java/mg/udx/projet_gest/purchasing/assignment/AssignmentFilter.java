package mg.udx.projet_gest.purchasing.assignment;

import jakarta.persistence.criteria.Predicate;
import mg.udx.projet_gest.identity.auth.AppUserDetails;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Filtres et périmètre de lecture du parc (FR-F6). */
public record AssignmentFilter(
        String q,
        UUID agencyId,
        UUID serviceId,
        UUID userId,
        AssignmentEntity.Status status,
        String condition,
        String categoryCode
) {

    public Specification<AssignmentEntity> toSpecification(AppUserDetails actor) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Jointures externes : un bien sans détenteur doit rester visible.
            var userJoin = root.join("user", jakarta.persistence.criteria.JoinType.LEFT);
            var serviceJoin = root.join("service", jakarta.persistence.criteria.JoinType.LEFT);
            var agencyJoin = root.join("agency", jakarta.persistence.criteria.JoinType.LEFT);

            List<String> roles = actor.roleCodes();
            boolean global = roles.contains("ADMINISTRATEUR") || roles.contains("GESTIONNAIRE") || roles.contains("AUDITEUR");
            if (!global) {
                if (roles.contains("RESPONSABLE") && actor.agencyId() != null) {
                    predicates.add(cb.equal(agencyJoin.get("id"), actor.agencyId()));
                } else {
                    predicates.add(cb.equal(userJoin.get("id"), actor.id()));
                }
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (agencyId != null) {
                predicates.add(cb.equal(agencyJoin.get("id"), agencyId));
            }
            if (serviceId != null) {
                predicates.add(cb.equal(serviceJoin.get("id"), serviceId));
            }
            if (userId != null) {
                predicates.add(cb.equal(userJoin.get("id"), userId));
            }
            if (condition != null && !condition.isBlank()) {
                predicates.add(cb.equal(root.get("condition"), condition));
            }
            if (categoryCode != null && !categoryCode.isBlank()) {
                var orderLine = root.join("orderLine", jakarta.persistence.criteria.JoinType.LEFT);
                var item = orderLine.join("item", jakarta.persistence.criteria.JoinType.LEFT);
                var category = item.join("category", jakarta.persistence.criteria.JoinType.LEFT);
                predicates.add(cb.equal(category.get("code"), categoryCode));
            }
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("inventoryNumber")), like),
                        cb.like(cb.lower(root.get("assetName")), like),
                        cb.like(cb.lower(userJoin.get("firstName")), like),
                        cb.like(cb.lower(userJoin.get("lastName")), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
