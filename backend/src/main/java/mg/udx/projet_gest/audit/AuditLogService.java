package mg.udx.projet_gest.audit;

import mg.udx.projet_gest.common.web.PageResponse;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Journal d'audit consultable (FR-H3). */
@Service
public class AuditLogService {

    private final JdbcClient jdbc;

    public AuditLogService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditEntry> list(String entityType, UUID entityId, UUID actorId, String action,
                                         LocalDate from, LocalDate to, int page, int size) {
        String where = """
                where (cast(:entityType as text) is null or a.entity_type = cast(:entityType as text))
                  and (cast(:entityId as uuid) is null or a.entity_id = cast(:entityId as uuid))
                  and (cast(:actorId as uuid) is null or a.actor_id = cast(:actorId as uuid))
                  and (cast(:action as text) is null or a.action = cast(:action as text))
                  and (cast(:from as date) is null or a.created_at >= cast(:from as date))
                  and (cast(:to as date) is null or a.created_at < cast(:to as date) + interval '1 day')
                """;

        long total = jdbc.sql("select count(*) from audit_log a " + where)
                .param("entityType", blankToNull(entityType))
                .param("entityId", entityId)
                .param("actorId", actorId)
                .param("action", blankToNull(action))
                .param("from", from)
                .param("to", to)
                .query(Long.class)
                .single();

        int limited = Math.min(Math.max(size, 1), 100);
        List<AuditEntry> content = jdbc.sql("""
                        select a.id, a.entity_type, a.entity_id, a.action, a.status_before, a.status_after,
                               coalesce(u.first_name || ' ' || u.last_name, 'Système') as actor,
                               a.payload::text as payload, a.created_at
                        from audit_log a
                        left join users u on u.id = a.actor_id
                        """ + where + """
                        order by a.created_at desc, a.id desc
                        limit :size offset :offset
                        """)
                .param("entityType", blankToNull(entityType))
                .param("entityId", entityId)
                .param("actorId", actorId)
                .param("action", blankToNull(action))
                .param("from", from)
                .param("to", to)
                .param("size", limited)
                .param("offset", Math.max(page, 0) * limited)
                .query((rs, rowNum) -> new AuditEntry(
                        rs.getLong("id"),
                        rs.getString("entity_type"),
                        rs.getObject("entity_id", UUID.class),
                        rs.getString("action"),
                        rs.getString("status_before"),
                        rs.getString("status_after"),
                        rs.getString("actor"),
                        rs.getString("payload"),
                        rs.getTimestamp("created_at") == null ? null
                                : rs.getTimestamp("created_at").toInstant()))
                .list();

        return new PageResponse<>(content, Math.max(page, 0), limited, total,
                (int) Math.ceil(total / (double) limited));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    public record AuditEntry(
            long id,
            String entityType,
            UUID entityId,
            String action,
            String statusBefore,
            String statusAfter,
            String actor,
            String payload,
            java.time.Instant createdAt
    ) {
    }
}
