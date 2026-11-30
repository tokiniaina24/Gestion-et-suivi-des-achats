package mg.udx.projet_gest.common.error;

import org.slf4j.MDC;

import java.util.UUID;

/**
 * Trace courte, propagée dans les réponses d'erreur et les logs.
 * Le filtre HTTP la place dans le MDC ; hors requête, on en génère une.
 */
public final class TraceId {

    public static final String MDC_KEY = "traceId";
    public static final String HEADER = "X-Request-Id";

    private TraceId() {
    }

    public static String current() {
        String traceId = MDC.get(MDC_KEY);
        return traceId != null ? traceId : newTraceId();
    }

    public static String newTraceId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
