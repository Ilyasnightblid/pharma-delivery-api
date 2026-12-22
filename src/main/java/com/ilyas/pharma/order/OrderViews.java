package com.ilyas.pharma.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** The delivery code is only ever exposed to the patient. */
public final class OrderViews {
    private OrderViews() {}

    public record OrderView(Long id, Long pharmacyId, Long courierId, OrderStatus status, String deliveryAddress,
                            boolean prescriptionRequired, boolean coldChain, BigDecimal total, BigDecimal deliveryFee,
                            String deliveryCode, String rejectionReason, Instant createdAt, List<OrderLine> lines) {}

    public static OrderView forPatient(Order o) {
        return view(o, o.getDeliveryCode());
    }

    public static OrderView forStaff(Order o) {
        return view(o, null);
    }

    private static OrderView view(Order o, String code) {
        return new OrderView(o.getId(), o.getPharmacyId(), o.getCourierId(), o.getStatus(), o.getDeliveryAddress(),
                o.isPrescriptionRequired(), o.isColdChain(), o.getTotal(), o.getDeliveryFee(), code,
                o.getRejectionReason(), o.getCreatedAt(), List.copyOf(o.getLines()));
    }
}
