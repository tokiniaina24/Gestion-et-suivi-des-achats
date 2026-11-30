package mg.udx.projet_gest.numbering;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;

/**
 * Numérotation métier : `DA-2026-00125`, `BC-2026-0012`.
 *
 * <p>La séquence est incrémentée dans la transaction appelante : un rollback
 * n'immobilise donc aucun numéro. L'`upsert … returning` verrouille la ligne
 * (document_type, year) et reste sûr en concurrence.</p>
 */
@Service
public class NumberingService {

    private final JdbcClient jdbcClient;

    public NumberingService(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Types de documents numérotés (préfixe, largeur de la séquence). */
    public enum DocumentType {
        DEMANDE("DA", 5),
        COMMANDE("BC", 4),
        RECEPTION("BR", 4);

        private final String prefix;
        private final int padding;

        DocumentType(String prefix, int padding) {
            this.prefix = prefix;
            this.padding = padding;
        }

        public String format(int year, long value) {
            return String.format("%s-%d-%0" + padding + "d", prefix, year, value);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public String next(DocumentType type) {
        return next(type, Year.now().getValue());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public String next(DocumentType type, int year) {
        Long value = jdbcClient.sql("""
                        insert into number_sequences (document_type, year, last_value)
                        values (:type, :year, 1)
                        on conflict (document_type, year)
                        do update set last_value = number_sequences.last_value + 1
                        returning last_value
                        """)
                .param("type", type.name())
                .param("year", year)
                .query(Long.class)
                .single();
        return type.format(year, value == null ? 1L : value);
    }

    /**
     * Numéro d'inventaire par catégorie : `INFO-2026-015`, `MOB-2026-004`.
     * La séquence est distincte par préfixe (`INV:INFO`, `INV:MOB`).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public String nextInventory(String prefix, int padding) {
        int year = Year.now().getValue();
        Long value = jdbcClient.sql("""
                        insert into number_sequences (document_type, year, last_value)
                        values (:type, :year, 1)
                        on conflict (document_type, year)
                        do update set last_value = number_sequences.last_value + 1
                        returning last_value
                        """)
                .param("type", "INV:" + prefix.toUpperCase())
                .param("year", year)
                .query(Long.class)
                .single();
        return String.format("%s-%d-%0" + padding + "d", prefix.toUpperCase(), year, value == null ? 1L : value);
    }
}
