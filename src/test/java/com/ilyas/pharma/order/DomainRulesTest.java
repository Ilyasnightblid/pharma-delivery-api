package com.ilyas.pharma.order;

import static org.junit.jupiter.api.Assertions.*;

import com.ilyas.pharma.common.Geo;
import org.junit.jupiter.api.Test;

class DomainRulesTest {

    @Test
    void distanceBetweenCasablancaAndRabatIsAbout87Km() {
        assertEquals(87, Geo.distanceKm(33.5731, -7.5898, 34.0209, -6.8416), 2);
    }

    @Test
    void deliveryFeeIsFlatForTwoKmThenPerKm() {
        assertEquals("10.00", OrderService.deliveryFee(1.5).toPlainString());
        assertEquals("19.00", OrderService.deliveryFee(5).toPlainString());
    }

    @Test
    void statusMachineRejectsShortcuts() {
        assertFalse(OrderStatus.AWAITING_PRESCRIPTION.canMoveTo(OrderStatus.PREPARING));
        assertFalse(OrderStatus.IN_DELIVERY.canMoveTo(OrderStatus.CANCELLED));
        assertFalse(OrderStatus.DELIVERED.canMoveTo(OrderStatus.IN_DELIVERY));
        assertTrue(OrderStatus.IN_DELIVERY.canMoveTo(OrderStatus.DELIVERED));
    }

    @Test
    void fileTypeComesFromTheSignature() {
        assertEquals("application/pdf", FileTypes.detect("%PDF-1.7".getBytes()).orElseThrow());
        assertTrue(FileTypes.detect("<script>".getBytes()).isEmpty());
    }
}
