package mg.udx.projet_gest.identity.user;

import mg.udx.projet_gest.identity.user.dto.UserSummary;
import org.springframework.data.jpa.domain.Specification;
import java.util.UUID;

/** Filtres de la liste des utilisateurs (doc 05 §5.4). */
public record UserFilter(String q, String role, UUID agencyId, UUID serviceId, Boolean active) {

    public Specification<UserEntity> toSpecification() {
        return (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            predicates.add(cb.isNull(root.get("deletedAt")));

            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("firstName")), like),
                        cb.like(cb.lower(root.get("lastName")), like),
                        cb.like(cb.lower(root.get("email")), like),
                        cb.like(cb.lower(root.get("employeeNumber")), like)));
            }
            if (role != null && !role.isBlank()) {
                predicates.add(cb.equal(root.join("roles").get("code"), role));
                query.distinct(true);
            }
            if (agencyId != null) {
                predicates.add(cb.equal(root.get("agency").get("id"), agencyId));
            }
            if (serviceId != null) {
                predicates.add(cb.equal(root.get("service").get("id"), serviceId));
            }
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    public static UserFilter of(String q, String role, String agencyId, String serviceId, Boolean active) {
        return new UserFilter(q, role, parse(agencyId), parse(serviceId), active);
    }

    private static UUID parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
