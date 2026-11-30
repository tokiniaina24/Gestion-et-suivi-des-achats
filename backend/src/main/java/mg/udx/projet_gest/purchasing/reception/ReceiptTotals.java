package mg.udx.projet_gest.purchasing.reception;

import mg.udx.projet_gest.purchasing.order.PurchaseOrderEntity;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderLineEntity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Agrégats de réception partagés par les services commande et réception. */
public final class ReceiptTotals {

    private ReceiptTotals() {
    }

    /** Somme des quantités reçues par ligne de commande, réceptions annulées exclues. */
    public static Map<UUID, BigDecimal> byLine(List<ReceptionEntity> receptions) {
        Map<UUID, BigDecimal> received = new HashMap<>();
        for (ReceptionEntity reception : receptions) {
            if (reception.getStatus() == ReceptionEntity.Status.ANNULEE) {
                continue;
            }
            for (ReceptionLineEntity line : reception.getLines()) {
                received.merge(line.getOrderLine().getId(), line.getQuantityReceived(), BigDecimal::add);
            }
        }
        return received;
    }

    public static boolean isComplete(PurchaseOrderEntity order, Map<UUID, BigDecimal> received) {
        return order.getLines().stream().allMatch(line ->
                received.getOrDefault(line.getId(), BigDecimal.ZERO).compareTo(line.getQuantity()) >= 0);
    }

    /** Avancement global 0…1, plafonné par ligne pour ne jamais dépasser 100 %. */
    public static BigDecimal ratio(PurchaseOrderEntity order, Map<UUID, BigDecimal> received) {
        BigDecimal ordered = order.getLines().stream()
                .map(PurchaseOrderLineEntity::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (ordered.signum() == 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal done = order.getLines().stream()
                .map(line -> received.getOrDefault(line.getId(), BigDecimal.ZERO).min(line.getQuantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return done.divide(ordered, 3, RoundingMode.HALF_UP);
    }
}
