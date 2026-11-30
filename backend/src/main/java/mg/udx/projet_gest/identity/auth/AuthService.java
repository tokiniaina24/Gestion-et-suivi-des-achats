package mg.udx.projet_gest.identity.auth;

import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import mg.udx.projet_gest.identity.user.UserEntity;
import mg.udx.projet_gest.identity.user.UserRepository;
import mg.udx.projet_gest.identity.user.dto.UserSummary;
import mg.udx.projet_gest.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Authentification, rotation des sessions et changement de mot de passe.
 *
 * <p>Les méthodes d'authentification sont transactionnelles sans rollback sur
 * {@link ApiException} : un échec doit tout de même enregistrer l'incrément du
 * compteur d'échecs (verrouillage après 5 tentatives).</p>
 */
@Service
public class AuthService {

    private static final String GENERIC_MESSAGE = "Identifiants invalides.";
    private static final int MAX_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Duration refreshTokenTtl;

    public AuthService(UserRepository users,
                       RefreshTokenRepository refreshTokens,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       @Value("${app.jwt.refresh-token-ttl}") Duration refreshTokenTtl) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenTtl = refreshTokenTtl;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Session login(String email, String password, String userAgent, String ipAddress) {
        UserEntity user = users.findByEmailIgnoreCaseAndDeletedAtIsNull(email)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTHENTICATION_FAILED, GENERIC_MESSAGE));

        if (!user.isActive()) {
            throw new ApiException(ErrorCode.AUTHENTICATION_FAILED, GENERIC_MESSAGE);
        }

        Instant now = Instant.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw new ApiException(ErrorCode.AUTHENTICATION_FAILED,
                    "Compte temporairement verrouillé. Réessayez dans quelques minutes.");
        }

        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            user.setFailedAttempts(user.getFailedAttempts() + 1);
            if (user.getFailedAttempts() >= MAX_ATTEMPTS) {
                user.setLockedUntil(now.plus(LOCK_DURATION));
                user.setFailedAttempts(0);
            }
            throw new ApiException(ErrorCode.AUTHENTICATION_FAILED, GENERIC_MESSAGE);
        }

        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(now);
        user.setUpdatedAt(now);

        return issueSession(user, userAgent, ipAddress);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Session refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new ApiException(ErrorCode.AUTHENTICATION_FAILED, "Session expirée. Reconnectez-vous.");
        }
        Instant now = Instant.now();
        RefreshTokenEntity stored = refreshTokens
                .findByTokenHashAndRevokedAtIsNull(hash(rawRefreshToken))
                .orElseThrow(() -> new ApiException(ErrorCode.AUTHENTICATION_FAILED,
                        "Session expirée. Reconnectez-vous."));

        if (stored.getExpiresAt().isBefore(now)) {
            stored.setRevokedAt(now);
            throw new ApiException(ErrorCode.AUTHENTICATION_FAILED, "Session expirée. Reconnectez-vous.");
        }

        UserEntity user = stored.getUser();
        if (!user.isActive() || user.getDeletedAt() != null) {
            stored.setRevokedAt(now);
            throw new ApiException(ErrorCode.AUTHENTICATION_FAILED, "Session expirée. Reconnectez-vous.");
        }

        // Rotation : l'ancien jeton ne peut plus être rejoué.
        stored.setRevokedAt(now);
        return issueSession(user, stored.getUserAgent(), stored.getIpAddress());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokens.findByTokenHashAndRevokedAtIsNull(hash(rawRefreshToken))
                .ifPresent(token -> token.setRevokedAt(Instant.now()));
    }

    @Transactional(readOnly = true)
    public UserSummary me(java.util.UUID userId) {
        return users.findByIdAndDeletedAtIsNull(userId)
                .map(UserSummary::from)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Utilisateur introuvable."));
    }

    @Transactional
    public void changePassword(java.util.UUID userId, String currentPassword, String newPassword) {
        // L'entité est rechargée dans la transaction : une entité détachée ne
        // verrait pas son hash persisté (piège corrigé par un test manuel).
        UserEntity user = users.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Utilisateur introuvable."));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "Le mot de passe actuel est incorrect.",
                    java.util.Map.of("currentPassword", "Mot de passe incorrect"));
        }
        validatePasswordPolicy(newPassword);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        user.setUpdatedAt(Instant.now());
    }

    public static void validatePasswordPolicy(String password) {
        java.util.Map<String, String> errors = new java.util.LinkedHashMap<>();
        if (password == null || password.length() < 10) {
            errors.put("newPassword", "Au moins 10 caractères");
        }
        if (password != null && !password.matches(".*[A-Z].*")) {
            errors.put("newPassword", "Au moins une majuscule");
        }
        if (password != null && !password.matches(".*[a-z].*")) {
            errors.put("newPassword", "Au moins une minuscule");
        }
        if (password != null && !password.matches(".*\\d.*")) {
            errors.put("newPassword", "Au moins un chiffre");
        }
        if (!errors.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "Le mot de passe ne respecte pas la politique de sécurité.", errors);
        }
    }

    private Session issueSession(UserEntity user, String userAgent, String ipAddress) {
        AppUserDetails principal = new AppUserDetails(user);
        String accessToken = jwtService.issue(principal);
        String refreshToken = newRawToken();

        RefreshTokenEntity entity = new RefreshTokenEntity();
        entity.setUser(user);
        entity.setTokenHash(hash(refreshToken));
        entity.setExpiresAt(Instant.now().plus(refreshTokenTtl));
        entity.setUserAgent(trim(userAgent));
        entity.setIpAddress(trim(ipAddress));
        entity.setCreatedAt(Instant.now());
        refreshTokens.save(entity);

        return new Session(accessToken, jwtService.accessTokenSeconds(), refreshToken,
                UserSummary.from(user), user.isMustChangePassword());
    }

    private static String newRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String hash(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Jeton nul");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }

    private static String trim(String value) {
        if (value == null) {
            return null;
        }
        return value.length() > 255 ? value.substring(0, 255) : value;
    }

    /** Résultat interne : le jeton de rafraîchissement est posé en cookie par le contrôleur. */
    public record Session(String accessToken,
                          long expiresIn,
                          String refreshToken,
                          UserSummary user,
                          boolean mustChangePassword) {
    }
}
