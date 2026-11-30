package mg.udx.projet_gest.dashboard;

import mg.udx.projet_gest.identity.auth.AppUserDetails;
import mg.udx.projet_gest.security.SecurityUtils;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Agrégats du tableau de bord (FR-B1…FR-B3), cache mémoire 60 s. */
@Service
public class DashboardService {

    private static final long TTL_SECONDS = 60;

    private final JdbcClient jdbc;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public DashboardService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Summary summary(LocalDate from, LocalDate to, UUID agencyFilter) {
        Scope scope = scope(agencyFilter);
        return cached("summary:" + from + ":" + to + ":" + scope.key(), Summary.class, () -> {
            Map<String, Object> requests = jdbc.sql("""
                            select count(*) as total,
                                   count(*) filter (where status in ('SOUMISE','EN_ATTENTE_VALIDATION')) as pending,
                                   count(*) filter (where status in ('VALIDEE','CONSULTATION_FOURNISSEURS','DEVIS_RECUS',
                                       'FOURNISSEUR_RETENU','COMMANDE_PASSEE','RECEPTIONNEE','AFFECTEE','CLOTUREE')) as validated,
                                   count(*) filter (where status = 'REJETEE') as rejected,
                                   count(*) filter (where status = 'BROUILLON') as draft
                            from purchase_requests pr
                            where pr.request_date between :from and :to
                              and (cast(:agencyId as uuid) is null or pr.agency_id = cast(:agencyId as uuid))
                              and (cast(:requesterId as uuid) is null or pr.requester_id = cast(:requesterId as uuid))
                            """)
                    .param("from", from).param("to", to)
                    .param("agencyId", scope.agencyId()).param("requesterId", scope.requesterId())
                    .query().singleRow();

            Map<String, Object> orders = jdbc.sql("""
                            select count(*) filter (where po.status in ('PREPAREE','ENVOYEE','CONFIRMEE','LIVREE_PARTIELLEMENT')) as in_progress,
                                   count(*) filter (where po.status in ('LIVREE','CLOTUREE')) as delivered,
                                   count(*) filter (where po.expected_delivery < current_date
                                       and po.status not in ('LIVREE','CLOTUREE','ANNULEE')) as late,
                                   coalesce(sum(po.total_amount) filter (where po.status <> 'ANNULEE'), 0) as total
                            from purchase_orders po
                            join purchase_requests pr on pr.id = po.request_id
                            where po.order_date between :from and :to
                              and (cast(:agencyId as uuid) is null or pr.agency_id = cast(:agencyId as uuid))
                              and (cast(:requesterId as uuid) is null or pr.requester_id = cast(:requesterId as uuid))
                            """)
                    .param("from", from).param("to", to)
                    .param("agencyId", scope.agencyId()).param("requesterId", scope.requesterId())
                    .query().singleRow();

            long awaitingReception = jdbc.sql("""
                            select count(*)
                            from purchase_orders po
                            join purchase_requests pr on pr.id = po.request_id
                            where po.status in ('ENVOYEE','CONFIRMEE','LIVREE_PARTIELLEMENT')
                              and (cast(:agencyId as uuid) is null or pr.agency_id = cast(:agencyId as uuid))
                              and (cast(:requesterId as uuid) is null or pr.requester_id = cast(:requesterId as uuid))
                            """)
                    .param("agencyId", scope.agencyId()).param("requesterId", scope.requesterId())
                    .query(Long.class).single();

            List<CategoryAmount> byCategory = jdbc.sql("""
                            select coalesce(c.code, 'AUTRE') as code,
                                   coalesce(c.label, 'Sans catégorie') as label,
                                   coalesce(sum(pol.line_amount), 0) as amount
                            from purchase_order_lines pol
                            join purchase_orders po on po.id = pol.order_id
                            join purchase_requests pr on pr.id = po.request_id
                            left join categories c on c.id = pr.category_id
                            where po.order_date between :from and :to and po.status <> 'ANNULEE'
                              and (cast(:agencyId as uuid) is null or pr.agency_id = cast(:agencyId as uuid))
                              and (cast(:requesterId as uuid) is null or pr.requester_id = cast(:requesterId as uuid))
                            group by coalesce(c.code, 'AUTRE'), coalesce(c.label, 'Sans catégorie')
                            order by amount desc
                            """)
                    .param("from", from).param("to", to)
                    .param("agencyId", scope.agencyId()).param("requesterId", scope.requesterId())
                    .query((rs, rowNum) -> new CategoryAmount(rs.getString("code"), rs.getString("label"),
                            rs.getBigDecimal("amount")))
                    .list();

            return new Summary(
                    new PeriodSummary(number(requests.get("total")), number(requests.get("pending")),
                            number(requests.get("validated")), number(requests.get("rejected")),
                            number(requests.get("draft"))),
                    new OrderSummary(number(orders.get("in_progress")), number(orders.get("delivered")),
                            number(orders.get("late"))),
                    awaitingReception,
                    (BigDecimal) orders.get("total"),
                    byCategory);
        });
    }

    @Transactional(readOnly = true)
    public List<MonthlyAmount> purchasesByMonth(int months, UUID agencyFilter) {
        Scope scope = scope(agencyFilter);
        YearMonth start = YearMonth.now().minusMonths(Math.max(months, 1) - 1L);
        return cached("month:" + months + ":" + scope.key(), List.class, () -> {
            List<MonthlyAmount> rows = jdbc.sql("""
                            select to_char(date_trunc('month', po.order_date), 'YYYY-MM') as month,
                                   coalesce(sum(po.total_amount), 0) as amount
                            from purchase_orders po
                            join purchase_requests pr on pr.id = po.request_id
                            where po.order_date >= :from and po.status <> 'ANNULEE'
                              and (cast(:agencyId as uuid) is null or pr.agency_id = cast(:agencyId as uuid))
                              and (cast(:requesterId as uuid) is null or pr.requester_id = cast(:requesterId as uuid))
                            group by 1
                            order by 1
                            """)
                    .param("from", start.atDay(1))
                    .param("agencyId", scope.agencyId()).param("requesterId", scope.requesterId())
                    .query((rs, rowNum) -> new MonthlyAmount(rs.getString("month"), rs.getBigDecimal("amount")))
                    .list();

            Map<String, BigDecimal> known = new LinkedHashMap<>();
            for (MonthlyAmount row : rows) {
                known.put(row.month(), row.amount());
            }
            List<MonthlyAmount> filled = new ArrayList<>();
            for (int i = 0; i < Math.max(months, 1); i++) {
                String month = start.plusMonths(i).toString();
                filled.add(new MonthlyAmount(month, known.getOrDefault(month, BigDecimal.ZERO)));
            }
            return filled;
        });
    }

    @Transactional(readOnly = true)
    public List<SupplierAmount> purchasesBySupplier(int limit, UUID agencyFilter) {
        Scope scope = scope(agencyFilter);
        return cached("supplier:" + limit + ":" + scope.key(), List.class, () -> jdbc.sql("""
                        select s.company_name as supplier, coalesce(sum(po.total_amount), 0) as amount
                        from purchase_orders po
                        join purchase_requests pr on pr.id = po.request_id
                        join suppliers s on s.id = po.supplier_id
                        where po.status <> 'ANNULEE'
                          and (cast(:agencyId as uuid) is null or pr.agency_id = cast(:agencyId as uuid))
                          and (cast(:requesterId as uuid) is null or pr.requester_id = cast(:requesterId as uuid))
                        group by s.company_name
                        order by amount desc
                        limit :limit
                        """)
                .param("limit", Math.max(limit, 1))
                .param("agencyId", scope.agencyId()).param("requesterId", scope.requesterId())
                .query((rs, rowNum) -> new SupplierAmount(rs.getString("supplier"), rs.getBigDecimal("amount")))
                .list());
    }

    @Transactional(readOnly = true)
    public PendingWork pending() {
        Scope scope = scope(null);
        long validations = jdbc.sql("""
                        select count(*)
                        from approvals a
                        join purchase_requests pr on pr.id = a.request_id
                        where a.decision = 'EN_ATTENTE' and pr.status = 'EN_ATTENTE_VALIDATION'
                          and (cast(:agencyId as uuid) is null or pr.agency_id = cast(:agencyId as uuid))
                          and (cast(:requesterId as uuid) is null or pr.requester_id = cast(:requesterId as uuid))
                        """)
                .param("agencyId", scope.agencyId()).param("requesterId", scope.requesterId())
                .query(Long.class).single();
        long receptions = jdbc.sql("""
                        select count(*)
                        from purchase_orders po
                        join purchase_requests pr on pr.id = po.request_id
                        where po.status in ('ENVOYEE','CONFIRMEE','LIVREE_PARTIELLEMENT')
                          and (cast(:agencyId as uuid) is null or pr.agency_id = cast(:agencyId as uuid))
                          and (cast(:requesterId as uuid) is null or pr.requester_id = cast(:requesterId as uuid))
                        """)
                .param("agencyId", scope.agencyId()).param("requesterId", scope.requesterId())
                .query(Long.class).single();
        return new PendingWork(validations, receptions);
    }

    // ------------------------------------------------------------------- outils

    private Scope scope(UUID agencyFilter) {
        AppUserDetails actor = SecurityUtils.currentUser();
        List<String> roles = actor.roleCodes();
        boolean global = roles.contains("ADMINISTRATEUR") || roles.contains("GESTIONNAIRE") || roles.contains("AUDITEUR");
        if (global) {
            return new Scope(agencyFilter, null);
        }
        if (roles.contains("RESPONSABLE") && actor.agencyId() != null) {
            return new Scope(actor.agencyId(), null);
        }
        return new Scope(null, actor.id());
    }

    @SuppressWarnings("unchecked")
    private <T> T cached(String key, Class<T> type, java.util.function.Supplier<T> loader) {
        CacheEntry entry = cache.get(key);
        if (entry != null && entry.expiresAt().isAfter(Instant.now())) {
            return (T) entry.value();
        }
        T value = loader.get();
        cache.put(key, new CacheEntry(value, Instant.now().plusSeconds(TTL_SECONDS)));
        return value;
    }

    private static long number(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }

    private record CacheEntry(Object value, Instant expiresAt) {
    }

    private record Scope(UUID agencyId, UUID requesterId) {
        String key() {
            return (agencyId == null ? "-" : agencyId.toString()) + "|" + (requesterId == null ? "-" : requesterId);
        }
    }

    public record PeriodSummary(long total, long pending, long validated, long rejected, long draft) {
    }

    public record OrderSummary(long inProgress, long delivered, long late) {
    }

    public record CategoryAmount(String code, String label, BigDecimal amount) {
    }

    public record MonthlyAmount(String month, BigDecimal amount) {
    }

    public record SupplierAmount(String supplier, BigDecimal amount) {
    }

    public record Summary(
            PeriodSummary requests,
            OrderSummary orders,
            long receptionsPending,
            BigDecimal totalPurchases,
            List<CategoryAmount> byCategory
    ) {
    }

    public record PendingWork(long validations, long receptions) {
    }
}
