package com.ilyas.pharma.order;

import com.ilyas.pharma.common.ApiException;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long patientId;
    private Long pharmacyId;
    private Long courierId;
    @Enumerated(EnumType.STRING)
    private OrderStatus status;
    private String deliveryAddress;
    private double latitude;
    private double longitude;
    private boolean prescriptionRequired;
    private boolean coldChain;
    private BigDecimal total;
    private BigDecimal deliveryFee;
    private String deliveryCode;
    private int failedCodeAttempts;
    private String rejectionReason;
    private Instant createdAt;
    /** Optimistic lock: two requests cannot change the same order at once. */
    @Version
    private long version;

    @ElementCollection
    @CollectionTable(name = "order_line", joinColumns = @JoinColumn(name = "order_id"))
    private List<OrderLine> lines = new ArrayList<>();

    protected Order() {}

    public Order(Long patientId, Long pharmacyId, String deliveryAddress, double latitude, double longitude,
                 List<OrderLine> lines, boolean prescriptionRequired, boolean coldChain,
                 BigDecimal deliveryFee, String deliveryCode) {
        this.patientId = patientId;
        this.pharmacyId = pharmacyId;
        this.deliveryAddress = deliveryAddress;
        this.latitude = latitude;
        this.longitude = longitude;
        this.lines = new ArrayList<>(lines);
        this.prescriptionRequired = prescriptionRequired;
        this.coldChain = coldChain;
        this.deliveryFee = deliveryFee;
        this.deliveryCode = deliveryCode;
        this.total = lines.stream()
                .map(l -> l.unitPrice().multiply(BigDecimal.valueOf(l.quantity())))
                .reduce(deliveryFee, BigDecimal::add);
        this.status = prescriptionRequired ? OrderStatus.AWAITING_PRESCRIPTION : OrderStatus.AWAITING_REVIEW;
        this.createdAt = Instant.now();
    }

    public void moveTo(OrderStatus target) {
        if (!status.canMoveTo(target)) {
            throw ApiException.conflict("Order cannot go from " + status + " to " + target);
        }
        status = target;
    }

    public void reject(String reason) {
        moveTo(OrderStatus.REJECTED);
        rejectionReason = reason;
    }

    public void assignTo(Long courier) {
        moveTo(OrderStatus.ASSIGNED);
        courierId = courier;
    }

    public void recordFailedCode() { failedCodeAttempts++; }

    public Long getId() { return id; }
    public Long getPatientId() { return patientId; }
    public Long getPharmacyId() { return pharmacyId; }
    public Long getCourierId() { return courierId; }
    public OrderStatus getStatus() { return status; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public boolean isPrescriptionRequired() { return prescriptionRequired; }
    public boolean isColdChain() { return coldChain; }
    public BigDecimal getTotal() { return total; }
    public BigDecimal getDeliveryFee() { return deliveryFee; }
    public String getDeliveryCode() { return deliveryCode; }
    public int getFailedCodeAttempts() { return failedCodeAttempts; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getCreatedAt() { return createdAt; }
    public List<OrderLine> getLines() { return lines; }
}
