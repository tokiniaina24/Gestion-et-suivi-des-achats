package mg.udx.projet_gest.purchasing.assignment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentRepository
        extends JpaRepository<AssignmentEntity, UUID>, JpaSpecificationExecutor<AssignmentEntity> {

    Optional<AssignmentEntity> findFirstByInventoryNumberAndStatus(String inventoryNumber, AssignmentEntity.Status status);

    List<AssignmentEntity> findByInventoryNumberOrderByAssignedOnAscCreatedAtAsc(String inventoryNumber);

    List<AssignmentEntity> findByReceptionLineId(UUID receptionLineId);

    /** Nombre d'unités distinctes déjà inventoriées pour une ligne de réception. */
    @Query("""
            select count(distinct a.inventoryNumber)
            from AssignmentEntity a
            where a.receptionLine.id = :lineId
            """)
    long countDistinctAssets(@Param("lineId") UUID lineId);

    @Query("""
            select a.receptionLine.id, count(distinct a.inventoryNumber)
            from AssignmentEntity a
            where a.receptionLine.id in :lineIds
            group by a.receptionLine.id
            """)
    List<Object[]> countDistinctAssetsByLine(@Param("lineIds") List<UUID> lineIds);
}
