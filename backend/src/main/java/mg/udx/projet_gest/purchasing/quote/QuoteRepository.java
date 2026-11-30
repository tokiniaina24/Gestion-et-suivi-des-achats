package mg.udx.projet_gest.purchasing.quote;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuoteRepository extends JpaRepository<QuoteEntity, UUID> {

    List<QuoteEntity> findByRequestIdOrderByAmountAsc(UUID requestId);

    Optional<QuoteEntity> findByRequestIdAndSupplierId(UUID requestId, UUID supplierId);
}
