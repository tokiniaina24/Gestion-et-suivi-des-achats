package mg.udx.projet_gest.system;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;

/**
 * Point d'entrée de diagnostic : prouve que l'application répond et que la base
 * est joignable, migrations appliquées.
 */
@RestController
@RequestMapping("/api/v1/system")
public class SystemController {

    private final JdbcClient jdbcClient;
    private final String version;

    public SystemController(JdbcClient jdbcClient, @Value("${app.info.version}") String version) {
        this.jdbcClient = jdbcClient;
        this.version = version;
    }

    @GetMapping("/info")
    public SystemInfo info() {
        return new SystemInfo("projet-gest", version, OffsetDateTime.now(), databaseStatus());
    }

    private DatabaseStatus databaseStatus() {
        try {
            return new DatabaseStatus(true, count("roles"), count("items"), count("users"), schemaVersion());
        } catch (DataAccessException e) {
            return new DatabaseStatus(false, null, null, null, null);
        }
    }

    private long count(String table) {
        Long value = jdbcClient.sql("select count(*) from " + table).query(Long.class).single();
        return value == null ? 0L : value;
    }

    private String schemaVersion() {
        return jdbcClient.sql("select coalesce(max(version), '0') from flyway_schema_history where success")
                .query(String.class)
                .single();
    }

    public record SystemInfo(String application,
                             String version,
                             OffsetDateTime time,
                             DatabaseStatus database) {
    }

    public record DatabaseStatus(boolean reachable,
                                 Long roles,
                                 Long items,
                                 Long users,
                                 String schemaVersion) {
    }
}
