package com.ilyas.pharma.config;

import com.ilyas.pharma.courier.Courier;
import com.ilyas.pharma.courier.CourierRepository;
import com.ilyas.pharma.common.ApiException;
import com.ilyas.pharma.pharmacy.Medicine;
import com.ilyas.pharma.pharmacy.MedicineRepository;
import com.ilyas.pharma.pharmacy.Pharmacy;
import com.ilyas.pharma.pharmacy.PharmacyRepository;
import com.ilyas.pharma.user.AccountService;
import com.ilyas.pharma.user.Role;
import com.ilyas.pharma.user.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Onboarding of pharmacies, medicines and professional accounts. */
@RestController
@RequestMapping("/api/admin")
@ResponseStatus(HttpStatus.CREATED)
public class AdminController {
    public record PharmacyRequest(@NotBlank String name, @NotBlank String city, @NotBlank String address,
                                  @DecimalMin("-90") @DecimalMax("90") double latitude,
                                  @DecimalMin("-180") @DecimalMax("180") double longitude, boolean onDuty) {}
    public record MedicineRequest(@NotBlank String name, boolean prescriptionRequired, boolean coldChain) {}
    public record AccountRequest(@NotBlank @Email String email, @NotBlank @Size(min = 8, max = 72) String password,
                                 @NotBlank String fullName) {}
    public record CourierRequest(@Valid @NotNull AccountRequest account, boolean coolBag) {}
    public record Created(Long id) {}

    private final PharmacyRepository pharmacies;
    private final MedicineRepository medicines;
    private final CourierRepository couriers;
    private final AccountService accounts;

    public AdminController(PharmacyRepository pharmacies, MedicineRepository medicines, CourierRepository couriers,
                           AccountService accounts) {
        this.pharmacies = pharmacies;
        this.medicines = medicines;
        this.couriers = couriers;
        this.accounts = accounts;
    }

    @PostMapping("/pharmacies")
    public Created pharmacy(@Valid @RequestBody PharmacyRequest r) {
        return new Created(pharmacies.save(
                new Pharmacy(r.name(), r.city(), r.address(), r.latitude(), r.longitude(), r.onDuty())).getId());
    }

    @PostMapping("/medicines")
    public Created medicine(@Valid @RequestBody MedicineRequest r) {
        return new Created(medicines.save(new Medicine(r.name(), r.prescriptionRequired(), r.coldChain())).getId());
    }

    @PostMapping("/pharmacies/{id}/pharmacists")
    public Created pharmacist(@PathVariable Long id, @Valid @RequestBody AccountRequest r) {
        if (!pharmacies.existsById(id)) {
            throw ApiException.notFound("Pharmacy");
        }
        return new Created(accounts.create(r.email(), r.password(), r.fullName(), Role.PHARMACIST, id).getId());
    }

    @PostMapping("/couriers")
    @Transactional
    public Created courier(@Valid @RequestBody CourierRequest r) {
        AccountRequest a = r.account();
        User user = accounts.create(a.email(), a.password(), a.fullName(), Role.COURIER, null);
        couriers.save(new Courier(user.getId(), r.coolBag()));
        return new Created(user.getId());
    }
}
