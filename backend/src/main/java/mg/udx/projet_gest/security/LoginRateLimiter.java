package mg.udx.projet_gest.security;

import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limitation des tentatives de connexion (NFR sécurité) : 10 échecs par IP et
 * par minute, fenêtre glissante en mémoire. Une connexion réussie remet le
 * compteur à zéro, donc les usages légitimes ne sont jamais bloqués.
 *
 * <p>Suffisant pour un déploiement mono-instance ; un compteur partagé (Redis)
 * prendrait le relais en cluster.</p>
 */
@Component
public class LoginRateLimiter {

    private static final int MAX_FAILURES = 10;
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    public void check(String clientKey) {
        Deque<Instant> window = failures.get(clientKey);
        if (window == null) {
            return;
        }
        Instant threshold = Instant.now().minus(WINDOW);
        synchronized (window) {
            while (!window.isEmpty() && window.peekFirst().isBefore(threshold)) {
                window.pollFirst();
            }
            if (window.size() >= MAX_FAILURES) {
                throw new ApiException(ErrorCode.TOO_MANY_REQUESTS,
                        "Trop de tentatives de connexion. Réessayez dans une minute.");
            }
        }
    }

    public void failure(String clientKey) {
        Deque<Instant> window = failures.computeIfAbsent(clientKey, key -> new ArrayDeque<>());
        synchronized (window) {
            window.addLast(Instant.now());
        }
    }

    public void success(String clientKey) {
        failures.remove(clientKey);
    }

    /** Remise à zéro explicite (déblocage après incident ou test). */
    public void reset(String clientKey) {
        failures.remove(clientKey);
    }
}
