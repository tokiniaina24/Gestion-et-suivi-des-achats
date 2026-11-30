package mg.udx.projet_gest.purchasing.order;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PurchaseOrderRepository
        extends JpaRepository<PurchaseOrderEntity, UUID>, JpaSpecificationExecutor<PurchaseOrderEntity> {

    List<PurchaseOrderEntity> findByRequestId(UUID requestId);

    Optional<PurchaseOrderEntity> findByQuoteId(UUID quoteId);

    /** Verrou pessimiste : sérialise les réceptions concurrentes d'une même commande. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select o from PurchaseOrderEntity o where o.id = :id")
    Optional<PurchaseOrderEntity> lockById(@org.springframework.data.repository.query.Param("id") UUID id);
}
