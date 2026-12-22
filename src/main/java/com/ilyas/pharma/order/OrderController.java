package com.ilyas.pharma.order;

import com.ilyas.pharma.config.CurrentUser;
import com.ilyas.pharma.order.OrderViews.OrderView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Patient side. */
@RestController
@RequestMapping("/api/orders")
public class OrderController {
    public record ItemRequest(@NotNull Long medicineId, @Min(1) @Max(10) int quantity) {}
    public record OrderRequest(@NotNull Long pharmacyId, @NotBlank @Size(max = 255) String address,
                               @DecimalMin("-90") @DecimalMax("90") double latitude,
                               @DecimalMin("-180") @DecimalMax("180") double longitude,
                               @NotEmpty @Size(max = 20) List<@Valid @NotNull ItemRequest> items) {}

    private final OrderService service;
    private final OrderRepository orders;

    public OrderController(OrderService service, OrderRepository orders) {
        this.service = service;
        this.orders = orders;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public OrderView place(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody OrderRequest r) {
        var items = r.items().stream().map(i -> new OrderService.Item(i.medicineId(), i.quantity())).toList();
        return OrderViews.forPatient(
                service.place(user.id(), r.pharmacyId(), r.address(), r.latitude(), r.longitude(), items));
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<OrderView> mine(@AuthenticationPrincipal CurrentUser user) {
        return orders.findByPatientIdOrderByIdDesc(user.id()).stream().map(OrderViews::forPatient).toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public OrderView one(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return OrderViews.forPatient(service.ownedByPatient(user.id(), id));
    }

    @PostMapping(path = "/{id}/prescription", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public OrderView prescription(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id,
                                  @RequestParam("file") MultipartFile file) throws IOException {
        return OrderViews.forPatient(service.attachPrescription(user.id(), id, file.getBytes()));
    }

    @PostMapping("/{id}/cancel")
    @Transactional
    public OrderView cancel(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return OrderViews.forPatient(service.cancel(user.id(), id));
    }
}
