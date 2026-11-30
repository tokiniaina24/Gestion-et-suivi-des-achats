package mg.udx.projet_gest.purchasing.reception;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ReceptionLineRepository extends JpaRepository<ReceptionLineEntity, UUID> {

    /** Lignes réceptionnées de commandes livrées (au moins partiellement), hors réceptions annulées. */
    @Query("""
            select rl from ReceptionLineEntity rl
            join fetch rl.reception r
            join fetch rl.orderLine ol
            join fetch ol.order o
            where r.status <> :cancelled
              and o.status in :statuses
            order by r.receptionDate desc, ol.lineNo asc
            """)
    List<ReceptionLineEntity> findAssignableLines(
            @Param("cancelled") ReceptionEntity.Status cancelled,
            @Param("statuses") Collection<mg.udx.projet_gest.purchasing.order.PurchaseOrderEntity.Status> statuses);

    List<ReceptionLineEntity> findByReceptionOrderId(UUID orderId);
}
