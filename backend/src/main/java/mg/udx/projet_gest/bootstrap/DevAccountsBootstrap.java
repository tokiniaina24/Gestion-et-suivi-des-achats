package mg.udx.projet_gest.bootstrap;

import mg.udx.projet_gest.identity.organization.AgencyRepository;
import mg.udx.projet_gest.identity.organization.ServiceEntity;
import mg.udx.projet_gest.identity.organization.OrgServiceRepository;
import mg.udx.projet_gest.identity.role.RoleEntity;
import mg.udx.projet_gest.identity.role.RoleRepository;
import mg.udx.projet_gest.identity.user.UserEntity;
import mg.udx.projet_gest.identity.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

/**
 * Comptes de démonstration pour les profils de développement et de test :
 * un demandeur, un responsable et un gestionnaire rattachés à l'agence de
 * Tôlagnaro. Jamais créés en production.
 */
@Component
@Profile({"dev", "test"})
@Order(2)
public class DevAccountsBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevAccountsBootstrap.class);
    private static final String PASSWORD = "Demo@2026x";

    private final UserRepository users;
    private final RoleRepository roles;
    private final AgencyRepository agencies;
    private final OrgServiceRepository services;
    private final PasswordEncoder passwordEncoder;

    public DevAccountsBootstrap(UserRepository users, RoleRepository roles, AgencyRepository agencies,
                                OrgServiceRepository services, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.roles = roles;
        this.agencies = agencies;
        this.services = services;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        createIfMissing("DEM-001", "Toky", "Rakoto", "demandeur@example.mg", "DEMANDEUR", "INFO");
        createIfMissing("RES-001", "Hery", "Randria", "responsable@example.mg", "RESPONSABLE", "FIN");
        createIfMissing("GES-001", "Miary", "Rasoa", "gestionnaire@example.mg", "GESTIONNAIRE", "ACH");
    }

    private void createIfMissing(String matricule, String firstName, String lastName, String email,
                                 String roleCode, String serviceCode) {
        if (users.findByEmailIgnoreCaseAndDeletedAtIsNull(email).isPresent()) {
            return;
        }
        Optional<RoleEntity> role = roles.findByCode(roleCode);
        if (role.isEmpty()) {
            return;
        }
        Optional<ServiceEntity> service = services.findAll().stream()
                .filter(candidate -> candidate.getCode().equals(serviceCode))
                .findFirst();

        UserEntity user = new UserEntity();
        user.setEmployeeNumber(matricule);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setRoles(java.util.Set.of(role.get()));
        user.setAgency(agencies.findAll().stream().findFirst().orElse(null));
        service.ifPresent(user::setService);
        user.setActive(true);
        user.setMustChangePassword(false);
        user.setCreatedAt(Instant.now());
        users.save(user);
        log.info("Compte de démonstration créé : {} ({})", email, roleCode);
    }
}
