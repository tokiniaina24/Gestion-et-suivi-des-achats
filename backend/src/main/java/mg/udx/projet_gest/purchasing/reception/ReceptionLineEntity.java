package mg.udx.projet_gest.purchasing.reception;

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
import mg.udx.projet_gest.purchasing.order.PurchaseOrderLineEntity;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "reception_lines")
@Getter
@Setter
@NoArgsConstructor
public class ReceptionLineEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reception_id", nullable = false)
    private ReceptionEntity reception;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_line_id", nullable = false)
    private PurchaseOrderLineEntity orderLine;

    @Column(name = "quantity_received", nullable = false, precision = 12, scale = 2)
    private BigDecimal quantityReceived;

    @Column(nullable = false, length = 15)
    private String condition = "NEUF";

    @Column(columnDefinition = "text")
    private String observations;
}
