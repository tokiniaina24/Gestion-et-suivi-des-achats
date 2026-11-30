package mg.udx.projet_gest.catalog.supplier;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record SupplierFilter(String q, UUID categoryId, Boolean active) {

    public Specification<SupplierEntity> toSpecification() {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isNull(root.get("deletedAt")));

            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("companyName")), like),
                        cb.like(cb.lower(root.get("contactName")), like),
                        cb.like(cb.lower(root.get("email")), like)));
            }
            if (categoryId != null) {
                Join<Object, Object> categories = root.join("categories");
                predicates.add(cb.equal(categories.get("id"), categoryId));
                query.distinct(true);
            }
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
