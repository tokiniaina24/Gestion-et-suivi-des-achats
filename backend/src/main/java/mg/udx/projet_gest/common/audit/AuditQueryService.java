package mg.udx.projet_gest.common.audit;

import mg.udx.projet_gest.purchasing.approval.dto.ApprovalDtos.TimelineEntry;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Lecture du journal d'audit pour la timeline d'une entité. */
@Service
public class AuditQueryService {

    private final JdbcClient jdbcClient;

    public AuditQueryService(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Transactional(readOnly = true)
    public List<TimelineEntry> timeline(String entityType, UUID entityId) {
        return jdbcClient.sql("""
                        select a.id, a.action, a.status_before, a.status_after, a.created_at, a.payload,
                               coalesce(u.first_name || ' ' || u.last_name, 'Système') as actor_name
                        from audit_log a
                        left join users u on u.id = a.actor_id
                        where a.entity_type = :entityType and a.entity_id = :entityId
                        order by a.created_at asc, a.id asc
                        """)
                .param("entityType", entityType)
                .param("entityId", entityId)
                .query((rs, rowNum) -> new TimelineEntry(
                        rs.getLong("id"),
                        rs.getString("action"),
                        rs.getString("status_before"),
                        rs.getString("status_after"),
                        rs.getString("actor_name"),
                        rs.getTimestamp("created_at").toInstant(),
                        rs.getString("payload")))
                .list();
    }
}
