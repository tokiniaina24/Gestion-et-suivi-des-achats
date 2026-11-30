package mg.udx.projet_gest.identity.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<UserEntity, UUID>, JpaSpecificationExecutor<UserEntity> {

    Optional<UserEntity> findByEmailIgnoreCaseAndDeletedAtIsNull(String email);

    Optional<UserEntity> findByIdAndDeletedAtIsNull(UUID id);

    boolean existsByEmailIgnoreCaseAndDeletedAtIsNull(String email);

    boolean existsByEmployeeNumber(String employeeNumber);

    @Query("""
            select count(distinct u)
            from UserEntity u join u.roles r
            where r.code = 'ADMINISTRATEUR' and u.active = true and u.deletedAt is null
            """)
    long countActiveAdmins();

    /** Porteurs actifs d'un rôle, éventuellement restreints à une agence (notifications). */
    @Query("""
            select distinct u
            from UserEntity u join u.roles r
            where r.code = :roleCode and u.active = true and u.deletedAt is null
              and (:agencyId is null or u.agency.id = :agencyId)
            """)
    List<UserEntity> findActiveByRole(@Param("roleCode") String roleCode, @Param("agencyId") UUID agencyId);
}
