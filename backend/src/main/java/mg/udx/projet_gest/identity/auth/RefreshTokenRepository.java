package mg.udx.projet_gest.identity.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, UUID> {

    Optional<RefreshTokenEntity> findByTokenHashAndRevokedAtIsNull(String tokenHash);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("""
            update RefreshTokenEntity t set t.revokedAt = :now
            where t.user.id = :userId and t.revokedAt is null
            """)
    void revokeAllForUser(UUID userId, java.time.Instant now);
}
