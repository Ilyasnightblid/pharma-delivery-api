package com.ilyas.pharma.order;

import java.util.Set;

/** Order life cycle. Every change goes through {@link #canMoveTo}. */
public enum OrderStatus {
    AWAITING_PRESCRIPTION,
    AWAITING_REVIEW,
    PREPARING,
    READY_FOR_PICKUP,
    ASSIGNED,
    IN_DELIVERY,
    DELIVERED,
    REJECTED,
    CANCELLED;

    private Set<OrderStatus> next() {
        return switch (this) {
            case AWAITING_PRESCRIPTION -> Set.of(AWAITING_REVIEW, REJECTED, CANCELLED);
            case AWAITING_REVIEW -> Set.of(PREPARING, REJECTED, CANCELLED);
            case PREPARING -> Set.of(READY_FOR_PICKUP, REJECTED, CANCELLED);
            case READY_FOR_PICKUP -> Set.of(ASSIGNED);
            case ASSIGNED -> Set.of(IN_DELIVERY);
            case IN_DELIVERY -> Set.of(DELIVERED);
            case DELIVERED, REJECTED, CANCELLED -> Set.of();
        };
    }

    public boolean canMoveTo(OrderStatus target) {
        return next().contains(target);
    }
}
