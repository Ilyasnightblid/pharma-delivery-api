package com.ilyas.pharma.courier;

import com.ilyas.pharma.common.Geo;
import com.ilyas.pharma.order.Order;
import com.ilyas.pharma.order.OrderRepository;
import com.ilyas.pharma.order.OrderStatus;
import com.ilyas.pharma.pharmacy.Pharmacy;
import com.ilyas.pharma.pharmacy.PharmacyRepository;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gives a ready order to the closest available courier. */
@Service
public class DispatchService {
    private final CourierRepository couriers;
    private final PharmacyRepository pharmacies;
    private final OrderRepository orders;

    public DispatchService(CourierRepository couriers, PharmacyRepository pharmacies, OrderRepository orders) {
        this.couriers = couriers;
        this.pharmacies = pharmacies;
        this.orders = orders;
    }

    /** Leaves the order READY_FOR_PICKUP when nobody can take it. */
    @Transactional
    public void dispatch(Order order) {
        Pharmacy pharmacy = pharmacies.findById(order.getPharmacyId()).orElseThrow();
        List<Courier> candidates = couriers.findByAvailableTrue().stream()
                .filter(c -> c.isCoolBag() || !order.isColdChain())
                .sorted(Comparator.comparingDouble(c -> Geo.distanceKm(
                        c.getLatitude(), c.getLongitude(), pharmacy.getLatitude(), pharmacy.getLongitude())))
                .toList();
        for (Courier candidate : candidates) {
            if (couriers.claim(candidate.getId()) == 1) {
                candidate.setAvailable(false);
                order.assignTo(candidate.getId());
                return;
            }
        }
    }

    /** Called when a courier becomes available: oldest waiting orders first. */
    @Transactional
    public void dispatchWaiting() {
        orders.findByStatusOrderById(OrderStatus.READY_FOR_PICKUP).forEach(this::dispatch);
    }
}
