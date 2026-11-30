package mg.udx.projet_gest.purchasing.assignment;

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
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.udx.projet_gest.identity.organization.AgencyEntity;
import mg.udx.projet_gest.identity.organization.ServiceEntity;
import mg.udx.projet_gest.identity.user.UserEntity;
import mg.udx.projet_gest.purchasing.order.PurchaseOrderLineEntity;
import mg.udx.projet_gest.purchasing.reception.ReceptionLineEntity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "assignments")
@Getter
@Setter
@NoArgsConstructor
public class AssignmentEntity {

    public enum Status {
        ACTIVE,
        REVOQUEE,
        RETOURNEE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_line_id")
    private PurchaseOrderLineEntity orderLine;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reception_line_id")
    private ReceptionLineEntity receptionLine;

    @Column(name = "asset_name", nullable = false)
    private String assetName;

    @Column(name = "inventory_number", nullable = false, length = 40)
    private String inventoryNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private ServiceEntity service;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agency_id")
    private AgencyEntity agency;

    @Column(name = "assigned_on", nullable = false)
    private LocalDate assignedOn = LocalDate.now();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assigned_by", nullable = false)
    private UserEntity assignedBy;

    @Column(nullable = false, length = 15)
    private String condition = "NEUF";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.ACTIVE;

    @Column(name = "released_on")
    private LocalDate releasedOn;

    @Column(columnDefinition = "text")
    private String notes;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;
}
