package mg.udx.projet_gest.identity.auth;

import mg.udx.projet_gest.identity.user.UserEntity;
import mg.udx.projet_gest.identity.user.UserRepository;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public AppUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public AppUserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return users.findByEmailIgnoreCaseAndDeletedAtIsNull(email)
                .map(AppUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("Utilisateur inconnu"));
    }

    @Transactional(readOnly = true)
    public AppUserDetails loadById(UUID id) {
        return users.findByIdAndDeletedAtIsNull(id)
                .map(AppUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("Utilisateur inconnu"));
    }

    @Transactional(readOnly = true)
    public AppUserDetails from(UserEntity user) {
        return new AppUserDetails(user);
    }
}
