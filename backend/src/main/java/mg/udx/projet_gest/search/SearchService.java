package mg.udx.projet_gest.search;

import mg.udx.projet_gest.identity.auth.AppUserDetails;
import mg.udx.projet_gest.security.SecurityUtils;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Recherche globale (FR-S1) : demandes, commandes, fournisseurs, biens — périmètre appliqué. */
@Service
public class SearchService {

    private final JdbcClient jdbc;

    public SearchService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<Hit> global(String q) {
        if (q == null || q.trim().length() < 2) {
            return List.of();
        }
        AppUserDetails actor = SecurityUtils.currentUser();
        List<String> roles = actor.roleCodes();
        boolean global = roles.contains("ADMINISTRATEUR") || roles.contains("GESTIONNAIRE") || roles.contains("AUDITEUR");
        UUID agencyId = !global && roles.contains("RESPONSABLE") ? actor.agencyId() : null;
        UUID requesterId = !global && !roles.contains("RESPONSABLE") ? actor.id() : null;
        String like = "%" + q.trim().toLowerCase() + "%";

        return jdbc.sql("""
                        select 'DEMANDE' as kind, pr.id, pr.request_number as reference, pr.subject as label,
                               pr.status::text as detail
                        from purchase_requests pr
                        where pr.deleted_at is null
                          and (lower(pr.request_number) like :q or lower(pr.subject) like :q)
                          and (cast(:agencyId as uuid) is null or pr.agency_id = cast(:agencyId as uuid))
                          and (cast(:requesterId as uuid) is null or pr.requester_id = cast(:requesterId as uuid))
                        union all
                        select 'COMMANDE', po.id, po.order_number, s.company_name, po.status::text
                        from purchase_orders po
                        join suppliers s on s.id = po.supplier_id
                        join purchase_requests pr on pr.id = po.request_id
                        where lower(po.order_number) like :q or lower(s.company_name) like :q
                        union all
                        select 'FOURNISSEUR', s.id, s.company_name, coalesce(s.email, ''), 'Fournisseur'
                        from suppliers s
                        where s.deleted_at is null and lower(s.company_name) like :q
                        union all
                        select 'BIEN', a.id, a.inventory_number, a.asset_name, a.status::text
                        from assignments a
                        where lower(a.inventory_number) like :q or lower(a.asset_name) like :q
                        limit 24
                        """)
                .param("q", like)
                .param("agencyId", agencyId)
                .param("requesterId", requesterId)
                .query((rs, rowNum) -> new Hit(
                        rs.getString("kind"),
                        rs.getObject("id", UUID.class),
                        rs.getString("reference"),
                        rs.getString("label"),
                        rs.getString("detail")))
                .list();
    }

    public record Hit(String kind, UUID id, String reference, String label, String detail) {
    }
}
