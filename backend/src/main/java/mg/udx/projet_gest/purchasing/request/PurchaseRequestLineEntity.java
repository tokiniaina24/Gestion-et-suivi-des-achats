package mg.udx.projet_gest.purchasing.request;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.udx.projet_gest.catalog.item.ItemEntity;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "purchase_request_lines")
@Getter
@Setter
@NoArgsConstructor
public class PurchaseRequestLineEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false)
    private PurchaseRequestEntity request;

    @Column(name = "line_no", nullable = false)
    private int lineNo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "item_id")
    private ItemEntity item;

    @Column(nullable = false)
    private String designation;

    @Column(nullable = false)
    private BigDecimal quantity;

    @Column(nullable = false)
    private String unit = "UNITE";

    private String characteristics;

    @Column(name = "estimated_price")
    private BigDecimal estimatedPrice;

    public BigDecimal estimatedTotal() {
        return estimatedPrice == null ? BigDecimal.ZERO : estimatedPrice.multiply(quantity);
    }
}
