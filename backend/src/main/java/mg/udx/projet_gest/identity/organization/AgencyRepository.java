package mg.udx.projet_gest.identity.organization;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AgencyRepository extends JpaRepository<AgencyEntity, UUID> {
}
