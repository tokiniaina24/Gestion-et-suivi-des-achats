package mg.udx.projet_gest.purchasing.request;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface PurchaseRequestRepository
        extends JpaRepository<PurchaseRequestEntity, UUID>, JpaSpecificationExecutor<PurchaseRequestEntity> {

    Optional<PurchaseRequestEntity> findByIdAndDeletedAtIsNull(UUID id);
}
