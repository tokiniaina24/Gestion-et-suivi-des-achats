package mg.udx.projet_gest.catalog.item;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface ItemRepository extends JpaRepository<ItemEntity, UUID>, JpaSpecificationExecutor<ItemEntity> {

    Optional<ItemEntity> findByIdAndDeletedAtIsNull(UUID id);

    boolean existsByCodeIgnoreCase(String code);

    long countByCategoryIdAndDeletedAtIsNull(UUID categoryId);
}
