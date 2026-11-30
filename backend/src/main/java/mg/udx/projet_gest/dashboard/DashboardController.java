package mg.udx.projet_gest.dashboard;

import mg.udx.projet_gest.dashboard.DashboardService.MonthlyAmount;
import mg.udx.projet_gest.dashboard.DashboardService.PendingWork;
import mg.udx.projet_gest.dashboard.DashboardService.Summary;
import mg.udx.projet_gest.dashboard.DashboardService.SupplierAmount;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Tableau de bord — doc 05 §5.13. */
@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public Summary summary(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID agencyId) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.withDayOfMonth(1) : from;
        return dashboardService.summary(start, end, agencyId);
    }

    @GetMapping("/purchases-by-month")
    public List<MonthlyAmount> purchasesByMonth(@RequestParam(defaultValue = "12") int months,
                                                @RequestParam(required = false) UUID agencyId) {
        return dashboardService.purchasesByMonth(months, agencyId);
    }

    @GetMapping("/purchases-by-supplier")
    public List<SupplierAmount> purchasesBySupplier(@RequestParam(defaultValue = "5") int limit,
                                                    @RequestParam(required = false) UUID agencyId) {
        return dashboardService.purchasesBySupplier(limit, agencyId);
    }

    @GetMapping("/pending")
    public PendingWork pending() {
        return dashboardService.pending();
    }
}
