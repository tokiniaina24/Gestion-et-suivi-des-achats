package mg.udx.projet_gest.identity.auth;

import mg.udx.projet_gest.identity.user.UserEntity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Principal applicatif : identité, rôles et périmètre organisationnel. */
public class AppUserDetails implements UserDetails {

    private final UUID id;
    private final String email;
    private final String password;
    private final String fullName;
    private final UUID agencyId;
    private final UUID serviceId;
    private final boolean active;
    private final boolean mustChangePassword;
    private final List<GrantedAuthority> authorities;

    public AppUserDetails(UserEntity user) {
        this.id = user.getId();
        this.email = user.getEmail();
        this.password = user.getPasswordHash();
        this.fullName = user.fullName();
        this.agencyId = user.getAgency() != null ? user.getAgency().getId() : null;
        this.serviceId = user.getService() != null ? user.getService().getId() : null;
        this.active = user.isActive();
        this.mustChangePassword = user.isMustChangePassword();
        this.authorities = user.getRoles().stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority(role.authority()))
                .toList();
    }

    public UUID id() {
        return id;
    }

    public String fullName() {
        return fullName;
    }

    public UUID agencyId() {
        return agencyId;
    }

    public UUID serviceId() {
        return serviceId;
    }

    public boolean mustChangePassword() {
        return mustChangePassword;
    }

    public List<String> roleCodes() {
        return authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .map(authority -> authority.replace("ROLE_", ""))
                .sorted()
                .toList();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }
}
