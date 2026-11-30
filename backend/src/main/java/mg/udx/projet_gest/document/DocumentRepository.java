package mg.udx.projet_gest.document;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<DocumentEntity, UUID> {

    List<DocumentEntity> findByEntityTypeAndEntityIdAndDeletedAtIsNullOrderByCreatedAtDesc(
            DocumentEntity.EntityType entityType, UUID entityId);
}
