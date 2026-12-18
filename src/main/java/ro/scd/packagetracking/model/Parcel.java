package ro.scd.packagetracking.model;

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
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Table 5: the central entity. Named "Parcel" (not "Package") to avoid a clash with java.lang.Package;
 * the REST API still exposes it under /api/packages.
 */
@Entity
@Table(name = "parcels")
@Getter
@Setter
@NoArgsConstructor
public class Parcel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String trackingNumber;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private double weightKg;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ParcelStatus status = ParcelStatus.CREATED;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private String destinationAddress;

    @Column(nullable = false, length = 80)
    private String destinationCity;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime deliveredAt;

    private LocalDate expectedDelivery;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private Customer sender;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private Customer recipient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "origin_warehouse_id", nullable = false)
    private Warehouse originWarehouse;

    // children are removed together with the parcel
    @OneToMany(mappedBy = "parcel", cascade = CascadeType.REMOVE)
    private List<TrackingEvent> events = new ArrayList<>();

    @OneToMany(mappedBy = "parcel", cascade = CascadeType.REMOVE)
    private List<Delivery> deliveries = new ArrayList<>();

    @OneToMany(mappedBy = "parcel", cascade = CascadeType.REMOVE)
    private List<Payment> payments = new ArrayList<>();

    @OneToMany(mappedBy = "parcel", cascade = CascadeType.REMOVE)
    private List<Notification> notifications = new ArrayList<>();
}
