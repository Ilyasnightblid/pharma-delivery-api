package com.ilyas.pharma.order;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByPatientIdOrderByIdDesc(Long patientId);
    List<Order> findByPharmacyIdOrderByIdDesc(Long pharmacyId);
    List<Order> findByCourierIdOrderByIdDesc(Long courierId);
    List<Order> findByStatusOrderById(OrderStatus status);
}
