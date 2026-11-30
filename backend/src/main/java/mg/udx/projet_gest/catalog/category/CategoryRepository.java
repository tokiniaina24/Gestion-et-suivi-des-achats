package mg.udx.projet_gest.catalog.category;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<CategoryEntity, UUID> {

    List<CategoryEntity> findAllByDeletedAtIsNullOrderByPositionAsc();

    Optional<CategoryEntity> findByIdAndDeletedAtIsNull(UUID id);

    boolean existsByCodeIgnoreCase(String code);
}
