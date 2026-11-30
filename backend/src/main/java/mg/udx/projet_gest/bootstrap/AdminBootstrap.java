package mg.udx.projet_gest.bootstrap;

import mg.udx.projet_gest.identity.role.RoleEntity;
import mg.udx.projet_gest.identity.role.RoleRepository;
import mg.udx.projet_gest.identity.user.UserEntity;
import mg.udx.projet_gest.identity.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

/**
 * Crée l'administrateur initial si la table des comptes est vide.
 * Le mot de passe vient de l'environnement et doit être changé à la première
 * connexion — aucun hash n'est écrit en dur dans une migration.
 */
@Component
@Order(1)
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.admin-email:admin@example.mg}")
    private String adminEmail;

    @Value("${app.bootstrap.admin-password:Admin@2026}")
    private String adminPassword;

    public AdminBootstrap(UserRepository users, RoleRepository roles, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // Ne dépend pas de l'ordre des autres initialiseurs : on vérifie
        // l'absence d'administrateur, pas le nombre total de comptes.
        if (users.countActiveAdmins() > 0
                || users.findByEmailIgnoreCaseAndDeletedAtIsNull(adminEmail.trim().toLowerCase()).isPresent()) {
            return;
        }

        RoleEntity adminRole = roles.findByCode("ADMINISTRATEUR")
                .orElseThrow(() -> new IllegalStateException("Rôle ADMINISTRATEUR absent : migration V1 non appliquée ?"));

        UserEntity admin = new UserEntity();
        admin.setEmployeeNumber("ADM-001");
        admin.setFirstName("Admin");
        admin.setLastName("Système");
        admin.setEmail(adminEmail.trim().toLowerCase());
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setRoles(Set.of(adminRole));
        admin.setActive(true);
        admin.setMustChangePassword(true);
        admin.setCreatedAt(Instant.now());
        users.save(admin);

        log.warn("Compte administrateur initial créé : {} — changez son mot de passe à la première connexion "
                + "(APP_BOOTSTRAP_ADMIN_PASSWORD).", adminEmail);
    }
}
