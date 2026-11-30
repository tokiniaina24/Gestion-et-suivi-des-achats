package mg.udx.projet_gest.identity.auth;

import jakarta.validation.Valid;
import mg.udx.projet_gest.identity.auth.dto.AuthDtos.AuthResponse;
import mg.udx.projet_gest.identity.auth.dto.AuthDtos.ChangePassword;
import mg.udx.projet_gest.identity.auth.dto.AuthDtos.LoginRequest;
import mg.udx.projet_gest.identity.user.dto.UserSummary;
import mg.udx.projet_gest.security.LoginRateLimiter;
import mg.udx.projet_gest.security.SecurityUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    static final String REFRESH_COOKIE = "refresh_token";

    private final AuthService authService;
    private final LoginRateLimiter loginRateLimiter;
    private final boolean secureCookie;
    private final Duration refreshTokenTtl;

    public AuthController(AuthService authService,
                          LoginRateLimiter loginRateLimiter,
                          @Value("${app.cookies.secure:false}") boolean secureCookie,
                          @Value("${app.jwt.refresh-token-ttl}") Duration refreshTokenTtl) {
        this.authService = authService;
        this.loginRateLimiter = loginRateLimiter;
        this.secureCookie = secureCookie;
        this.refreshTokenTtl = refreshTokenTtl;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        String ip = clientIp(http);
        loginRateLimiter.check(ip);
        AuthService.Session session;
        try {
            session = authService.login(request.email(), request.password(), http.getHeader("User-Agent"), ip);
        } catch (RuntimeException failure) {
            loginRateLimiter.failure(ip);
            throw failure;
        }
        loginRateLimiter.success(ip);
        return withRefreshCookie(session);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        AuthService.Session session = authService.refresh(refreshToken);
        return withRefreshCookie(session);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        authService.logout(refreshToken);
        ResponseCookie cleared = baseCookie("").maxAge(Duration.ZERO).build();
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cleared.toString()).build();
    }

    @GetMapping("/me")
    public UserSummary me() {
        return authService.me(SecurityUtils.currentUserId());
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePassword request) {
        authService.changePassword(SecurityUtils.currentUserId(), request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<AuthResponse> withRefreshCookie(AuthService.Session session) {
        ResponseCookie cookie = baseCookie(session.refreshToken())
                .maxAge(refreshTokenTtl)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(new AuthResponse(session.accessToken(), session.expiresIn(), session.user()));
    }

    private ResponseCookie.ResponseCookieBuilder baseCookie(String value) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Lax")
                .path("/");
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
