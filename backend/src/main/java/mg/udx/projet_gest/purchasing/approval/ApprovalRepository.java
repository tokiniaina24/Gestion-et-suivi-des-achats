package mg.udx.projet_gest.purchasing.approval;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ApprovalRepository extends JpaRepository<ApprovalEntity, UUID> {

    List<ApprovalEntity> findByRequestIdOrderByLevelAsc(UUID requestId);
}
