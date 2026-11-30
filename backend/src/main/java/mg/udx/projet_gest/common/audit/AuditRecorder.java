package mg.udx.projet_gest.common.audit;

import mg.udx.projet_gest.security.SecurityUtils;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

/**
 * Journal d'audit append-only, écrit en JDBC dans la transaction métier
 * (aucune API de mise à jour ni de suppression n'existe).
 */
@Service
public class AuditRecorder {

    private final JdbcClient jdbcClient;
    private final ObjectMapper objectMapper;

    public AuditRecorder(JdbcClient jdbcClient, ObjectMapper objectMapper) {
        this.jdbcClient = jdbcClient;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String entityType,
                       UUID entityId,
                       String action,
                       String statusBefore,
                       String statusAfter,
                       Map<String, Object> payload) {
        UUID actorId = null;
        try {
            actorId = SecurityUtils.currentUserId();
        } catch (RuntimeException ignored) {
            // Action système (bootstrap, tâche planifiée) : pas d'acteur.
        }

        jdbcClient.sql("""
                        insert into audit_log
                            (entity_type, entity_id, action, status_before, status_after, actor_id, payload)
                        values (:entityType, :entityId, :action, :before, :after, :actorId, cast(:payload as jsonb))
                        """)
                .param("entityType", entityType)
                .param("entityId", entityId)
                .param("action", action)
                .param("before", statusBefore)
                .param("after", statusAfter)
                .param("actorId", actorId)
                .param("payload", payload == null ? "{}" : objectMapper.writeValueAsString(payload))
                .update();
    }
}
