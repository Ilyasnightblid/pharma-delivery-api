package com.ilyas.pharma.order;

import com.ilyas.pharma.common.ApiException;
import com.ilyas.pharma.config.CurrentUser;
import com.ilyas.pharma.courier.DispatchService;
import com.ilyas.pharma.order.OrderViews.OrderView;
import com.ilyas.pharma.pharmacy.CatalogController.StockView;
import com.ilyas.pharma.pharmacy.Medicine;
import com.ilyas.pharma.pharmacy.MedicineRepository;
import com.ilyas.pharma.pharmacy.PharmacyRepository;
import com.ilyas.pharma.pharmacy.StockItem;
import com.ilyas.pharma.pharmacy.StockRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Pharmacist side. Everything is scoped to the pharmacist's own pharmacy. */
@RestController
@RequestMapping("/api/pharmacist")
public class PharmacistController {
    public record StockRequest(@Min(0) int quantity, @NotNull @Positive BigDecimal price) {}
    public record RejectRequest(@NotBlank @Size(max = 255) String reason) {}
    public record DutyRequest(boolean onDuty) {}

    private final OrderService service;
    private final OrderRepository orders;
    private final PrescriptionRepository prescriptions;
    private final DispatchService dispatch;
    private final StockRepository stock;
    private final MedicineRepository medicines;
    private final PharmacyRepository pharmacies;

    public PharmacistController(OrderService service, OrderRepository orders, PrescriptionRepository prescriptions,
                                DispatchService dispatch, StockRepository stock, MedicineRepository medicines,
                                PharmacyRepository pharmacies) {
        this.service = service;
        this.orders = orders;
        this.prescriptions = prescriptions;
        this.dispatch = dispatch;
        this.stock = stock;
        this.medicines = medicines;
        this.pharmacies = pharmacies;
    }

    @GetMapping("/orders")
    @Transactional(readOnly = true)
    public List<OrderView> orders(@AuthenticationPrincipal CurrentUser user) {
        return orders.findByPharmacyIdOrderByIdDesc(user.pharmacyId()).stream().map(OrderViews::forStaff).toList();
    }

    @GetMapping("/orders/{id}/prescription")
    public ResponseEntity<byte[]> prescription(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        service.ownedByPharmacy(user.pharmacyId(), id);
        Prescription p = prescriptions.findById(id).orElseThrow(() -> ApiException.notFound("Prescription"));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, p.getContentType())
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(p.getData());
    }

    /** Accepting an order with a prescription means the pharmacist has checked it. */
    @PostMapping("/orders/{id}/accept")
    @Transactional
    public OrderView accept(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        Order order = service.ownedByPharmacy(user.pharmacyId(), id);
        order.moveTo(OrderStatus.PREPARING);
        return OrderViews.forStaff(order);
    }

    @PostMapping("/orders/{id}/reject")
    @Transactional
    public OrderView reject(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id,
                            @Valid @RequestBody RejectRequest request) {
        return OrderViews.forStaff(service.reject(user.pharmacyId(), id, request.reason()));
    }

    @PostMapping("/orders/{id}/ready")
    @Transactional
    public OrderView ready(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        Order order = service.ownedByPharmacy(user.pharmacyId(), id);
        order.moveTo(OrderStatus.READY_FOR_PICKUP);
        dispatch.dispatch(order);
        return OrderViews.forStaff(order);
    }

    @PutMapping("/stock/{medicineId}")
    @Transactional
    public StockView stock(@AuthenticationPrincipal CurrentUser user, @PathVariable Long medicineId,
                           @Valid @RequestBody StockRequest request) {
        Medicine medicine = medicines.findById(medicineId).orElseThrow(() -> ApiException.notFound("Medicine"));
        StockItem item = stock.findByPharmacyIdAndMedicineId(user.pharmacyId(), medicineId)
                .orElseGet(() -> stock.save(new StockItem(user.pharmacyId(), medicine, 0, request.price())));
        item.update(request.quantity(), request.price());
        return StockView.of(item);
    }

    @PutMapping("/on-duty")
    @Transactional
    public void onDuty(@AuthenticationPrincipal CurrentUser user, @RequestBody DutyRequest request) {
        pharmacies.findById(user.pharmacyId()).orElseThrow().setOnDuty(request.onDuty());
    }
}
