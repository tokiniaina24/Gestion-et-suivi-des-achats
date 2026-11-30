package mg.udx.projet_gest.export;

import mg.udx.projet_gest.identity.auth.AppUserDetails;
import mg.udx.projet_gest.security.SecurityUtils;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Exports CSV des listes (FR-B4) : colonnes alignées sur les écrans, périmètre appliqué. */
@Service
public class ExportService {

    private final JdbcClient jdbc;

    public ExportService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public String csv(Kind kind) {
        AppUserDetails actor = SecurityUtils.currentUser();
        List<String> roles = actor.roleCodes();
        boolean global = roles.contains("ADMINISTRATEUR") || roles.contains("GESTIONNAIRE") || roles.contains("AUDITEUR");
        UUID agencyId = !global && roles.contains("RESPONSABLE") ? actor.agencyId() : null;
        UUID requesterId = !global && !roles.contains("RESPONSABLE") ? actor.id() : null;

        return switch (kind) {
            case REQUESTS -> requests(agencyId, requesterId);
            case ORDERS -> orders(agencyId, requesterId);
            case ASSETS -> assets(agencyId, requesterId);
        };
    }

    private String requests(UUID agencyId, UUID requesterId) {
        List<List<String>> rows = jdbc.sql("""
                        select pr.request_number, pr.request_date, pr.subject, pr.status,
                               pr.priority, pr.estimated_budget,
                               u.first_name || ' ' || u.last_name as requester,
                               ag.name as agency, s.name as service, c.label as category
                        from purchase_requests pr
                        join users u on u.id = pr.requester_id
                        left join agencies ag on ag.id = pr.agency_id
                        left join services s on s.id = pr.service_id
                        left join categories c on c.id = pr.category_id
                        where pr.deleted_at is null
                          and (cast(:agencyId as uuid) is null or pr.agency_id = cast(:agencyId as uuid))
                          and (cast(:requesterId as uuid) is null or pr.requester_id = cast(:requesterId as uuid))
                        order by pr.request_date desc
                        limit 5000
                        """)
                .param("agencyId", agencyId)
                .param("requesterId", requesterId)
                .query((rs, rowNum) -> List.of(
                        str(rs.getString("request_number")),
                        str(rs.getDate("request_date")),
                        str(rs.getString("subject")),
                        str(rs.getString("status")),
                        str(rs.getString("priority")),
                        str(rs.getBigDecimal("estimated_budget")),
                        str(rs.getString("requester")),
                        str(rs.getString("agency")),
                        str(rs.getString("service")),
                        str(rs.getString("category"))))
                .list();
        return build(List.of("Numéro", "Date", "Objet", "Statut", "Priorité", "Budget",
                "Demandeur", "Agence", "Service", "Catégorie"), rows);
    }

    private String orders(UUID agencyId, UUID requesterId) {
        List<List<String>> rows = jdbc.sql("""
                        select po.order_number, po.order_date, po.status, s.company_name as supplier,
                               pr.request_number, po.total_amount, po.expected_delivery
                        from purchase_orders po
                        join suppliers s on s.id = po.supplier_id
                        join purchase_requests pr on pr.id = po.request_id
                        where (cast(:agencyId as uuid) is null or pr.agency_id = cast(:agencyId as uuid))
                          and (cast(:requesterId as uuid) is null or pr.requester_id = cast(:requesterId as uuid))
                        order by po.order_date desc
                        limit 5000
                        """)
                .param("agencyId", agencyId)
                .param("requesterId", requesterId)
                .query((rs, rowNum) -> List.of(
                        str(rs.getString("order_number")),
                        str(rs.getDate("order_date")),
                        str(rs.getString("status")),
                        str(rs.getString("supplier")),
                        str(rs.getString("request_number")),
                        str(rs.getBigDecimal("total_amount")),
                        str(rs.getDate("expected_delivery"))))
                .list();
        return build(List.of("Numéro", "Date", "Statut", "Fournisseur", "Demande", "Montant",
                "Livraison prévue"), rows);
    }

    private String assets(UUID agencyId, UUID requesterId) {
        List<List<String>> rows = jdbc.sql("""
                        select a.inventory_number, a.asset_name, a.status, a.condition,
                               u.first_name || ' ' || u.last_name as holder,
                               s.name as service, ag.name as agency, a.assigned_on
                        from assignments a
                        left join users u on u.id = a.user_id
                        left join services s on s.id = a.service_id
                        left join agencies ag on ag.id = a.agency_id
                        left join purchase_order_lines pol on pol.id = a.order_line_id
                        left join purchase_orders po on po.id = pol.order_id
                        left join purchase_requests pr on pr.id = po.request_id
                        where (cast(:agencyId as uuid) is null or pr.agency_id = cast(:agencyId as uuid))
                          and (cast(:requesterId as uuid) is null or pr.requester_id = cast(:requesterId as uuid))
                        order by a.assigned_on desc
                        limit 5000
                        """)
                .param("agencyId", agencyId)
                .param("requesterId", requesterId)
                .query((rs, rowNum) -> List.of(
                        str(rs.getString("inventory_number")),
                        str(rs.getString("asset_name")),
                        str(rs.getString("status")),
                        str(rs.getString("condition")),
                        str(rs.getString("holder")),
                        str(rs.getString("service")),
                        str(rs.getString("agency")),
                        str(rs.getDate("assigned_on"))))
                .list();
        return build(List.of("N° inventaire", "Bien", "Statut", "État", "Détenteur", "Service",
                "Agence", "Affecté le"), rows);
    }

    private static String build(List<String> header, List<List<String>> rows) {
        StringBuilder builder = new StringBuilder("\uFEFF");
        builder.append(String.join(";", header)).append('\n');
        for (List<String> row : rows) {
            builder.append(String.join(";", row)).append('\n');
        }
        return builder.toString();
    }

    private static String str(Object value) {
        if (value == null) {
            return "";
        }
        return "\"" + String.valueOf(value).replace("\"", "\"\"") + "\"";
    }

    public enum Kind {
        REQUESTS, ORDERS, ASSETS
    }
}
