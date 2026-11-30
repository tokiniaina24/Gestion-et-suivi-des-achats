package mg.udx.projet_gest.security;

import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import mg.udx.projet_gest.identity.auth.AppUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static AppUserDetails currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AppUserDetails principal)) {
            throw new ApiException(ErrorCode.AUTHENTICATION_FAILED, "Aucune session active.");
        }
        return principal;
    }

    public static UUID currentUserId() {
        return currentUser().id();
    }

    public static boolean hasRole(String code) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_" + code));
    }
}
