package com.ilyas.pharma.courier;

import com.ilyas.pharma.common.ApiException;
import com.ilyas.pharma.config.CurrentUser;
import com.ilyas.pharma.order.Order;
import com.ilyas.pharma.order.OrderRepository;
import com.ilyas.pharma.order.OrderStatus;
import com.ilyas.pharma.order.OrderViews;
import com.ilyas.pharma.order.OrderViews.OrderView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/courier")
public class CourierController {
    static final int MAX_CODE_ATTEMPTS = 5;

    public record StatusRequest(@DecimalMin("-90") @DecimalMax("90") double latitude,
                                @DecimalMin("-180") @DecimalMax("180") double longitude,
                                boolean available) {}
    public record DeliverRequest(@NotBlank @Pattern(regexp = "\\d{6}") String code) {}

    private final CourierRepository couriers;
    private final OrderRepository orders;
    private final DispatchService dispatch;

    public CourierController(CourierRepository couriers, OrderRepository orders, DispatchService dispatch) {
        this.couriers = couriers;
        this.orders = orders;
        this.dispatch = dispatch;
    }

    /** Position and availability; becoming available pulls the oldest waiting order. */
    @PutMapping("/status")
    @Transactional
    public void status(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody StatusRequest r) {
        Courier courier = couriers.findById(user.id()).orElseThrow(() -> ApiException.notFound("Courier"));
        boolean busy = orders.findByCourierIdOrderByIdDesc(user.id()).stream()
                .anyMatch(o -> o.getStatus() == OrderStatus.ASSIGNED || o.getStatus() == OrderStatus.IN_DELIVERY);
        if (busy && r.available()) {
            throw ApiException.conflict("Finish the current delivery first");
        }
        courier.report(r.latitude(), r.longitude(), r.available());
        if (r.available()) {
            dispatch.dispatchWaiting();
        }
    }

    @GetMapping("/orders")
    @Transactional(readOnly = true)
    public List<OrderView> orders(@AuthenticationPrincipal CurrentUser user) {
        return orders.findByCourierIdOrderByIdDesc(user.id()).stream().map(OrderViews::forStaff).toList();
    }

    @PostMapping("/orders/{id}/pickup")
    @Transactional
    public OrderView pickup(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        Order order = assigned(user, id);
        order.moveTo(OrderStatus.IN_DELIVERY);
        return OrderViews.forStaff(order);
    }

    /** The patient gives the code at the door. A wrong code is still counted, hence noRollbackFor. */
    @PostMapping("/orders/{id}/deliver")
    @Transactional(noRollbackFor = ApiException.class)
    public OrderView deliver(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id,
                             @Valid @RequestBody DeliverRequest request) {
        Order order = assigned(user, id);
        if (order.getStatus() != OrderStatus.IN_DELIVERY) {
            throw ApiException.conflict("Order is not in delivery");
        }
        if (order.getFailedCodeAttempts() >= MAX_CODE_ATTEMPTS) {
            throw ApiException.forbidden("Too many wrong codes, contact support");
        }
        if (!order.getDeliveryCode().equals(request.code())) {
            order.recordFailedCode();
            throw ApiException.badRequest("Wrong delivery code");
        }
        order.moveTo(OrderStatus.DELIVERED);
        return OrderViews.forStaff(order);
    }

    private Order assigned(CurrentUser user, Long orderId) {
        return orders.findById(orderId).filter(o -> user.id().equals(o.getCourierId()))
                .orElseThrow(() -> ApiException.notFound("Order"));
    }
}
