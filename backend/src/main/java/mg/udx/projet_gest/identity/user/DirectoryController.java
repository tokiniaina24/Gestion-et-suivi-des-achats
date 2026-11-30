package mg.udx.projet_gest.identity.user;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Annuaire minimal pour les sélecteurs (détenteur d'un bien, validateur…). */
@RestController
@RequestMapping("/api/v1/directory")
public class DirectoryController {

    private final UserRepository users;

    public DirectoryController(UserRepository users) {
        this.users = users;
    }

    @GetMapping("/users")
    @Transactional(readOnly = true)
    public List<DirectoryUser> users(@RequestParam(required = false) String q) {
        String needle = q == null ? "" : q.trim().toLowerCase();
        return users.findAll().stream()
                .filter(user -> user.getDeletedAt() == null && user.isActive())
                .filter(user -> needle.isEmpty()
                        || (user.getFirstName() + " " + user.getLastName()).toLowerCase().contains(needle)
                        || user.getEmail().toLowerCase().contains(needle))
                .sorted(Comparator.comparing(UserEntity::getLastName).thenComparing(UserEntity::getFirstName))
                .limit(100)
                .map(DirectoryUser::from)
                .toList();
    }

    public record DirectoryUser(
            UUID id,
            String firstName,
            String lastName,
            String email,
            String service,
            String agency
    ) {
        public static DirectoryUser from(UserEntity user) {
            return new DirectoryUser(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail(),
                    user.getService() == null ? null : user.getService().getName(),
                    user.getAgency() == null ? null : user.getAgency().getName());
        }
    }
}
