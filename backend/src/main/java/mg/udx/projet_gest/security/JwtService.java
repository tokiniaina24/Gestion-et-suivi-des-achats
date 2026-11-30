package mg.udx.projet_gest.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import mg.udx.projet_gest.identity.auth.AppUserDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/** Émission et vérification des access tokens HS256 (courte durée). */
@Service
public class JwtService {

    private final SecretKey key;
    private final Duration accessTokenTtl;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.access-token-ttl}") Duration accessTokenTtl) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("app.jwt.secret doit faire au moins 32 octets (HS256)");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.accessTokenTtl = accessTokenTtl;
    }

    public String issue(AppUserDetails principal) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(principal.id().toString())
                .claim("email", principal.getUsername())
                .claim("roles", principal.roleCodes())
                .claim("agencyId", principal.agencyId() != null ? principal.agencyId().toString() : null)
                .claim("serviceId", principal.serviceId() != null ? principal.serviceId().toString() : null)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTokenTtl)))
                .id(UUID.randomUUID().toString())
                .signWith(key)
                .compact();
    }

    /** @throws JwtException jeton invalide, expiré ou signature incorrecte */
    public UUID parseUserId(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return UUID.fromString(claims.getSubject());
    }

    public long accessTokenSeconds() {
        return accessTokenTtl.toSeconds();
    }
}
