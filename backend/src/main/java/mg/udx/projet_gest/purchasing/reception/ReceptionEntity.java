package mg.udx.projet_gest.purchasing.reception;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.udx.projet_gest.identity.user.UserEntity;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderEntity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "receptions")
@Getter
@Setter
@NoArgsConstructor
public class ReceptionEntity {

    public enum Status {
        PARTIELLE,
        COMPLETE,
        ANNULEE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "reception_number", nullable = false, unique = true)
    private String receptionNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private PurchaseOrderEntity order;

    @Column(name = "reception_date", nullable = false)
    private LocalDate receptionDate = LocalDate.now();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "received_by", nullable = false)
    private UserEntity receivedBy;

    @Column(name = "delivery_note_no", length = 60)
    private String deliveryNoteNo;

    @Column(columnDefinition = "text")
    private String observations;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PARTIELLE;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelled_by")
    private UserEntity cancelledBy;

    @Column(name = "cancel_reason", columnDefinition = "text")
    private String cancelReason;

    @Column(name = "created_at")
    private Instant createdAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "reception", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("id asc")
    private List<ReceptionLineEntity> lines = new ArrayList<>();

    public void addLine(ReceptionLineEntity line) {
        line.setReception(this);
        lines.add(line);
    }
}
