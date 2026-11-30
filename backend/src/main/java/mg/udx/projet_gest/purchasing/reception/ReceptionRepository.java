package mg.udx.projet_gest.purchasing.reception;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ReceptionRepository extends JpaRepository<ReceptionEntity, UUID> {

    List<ReceptionEntity> findByOrderIdOrderByReceptionDateDescCreatedAtDesc(UUID orderId);

    boolean existsByOrderIdAndStatusNot(UUID orderId, ReceptionEntity.Status status);
}
