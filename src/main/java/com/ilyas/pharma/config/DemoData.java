package com.ilyas.pharma.config;

import com.ilyas.pharma.courier.Courier;
import com.ilyas.pharma.courier.CourierRepository;
import com.ilyas.pharma.pharmacy.*;
import com.ilyas.pharma.user.AccountService;
import com.ilyas.pharma.user.Role;
import com.ilyas.pharma.user.UserRepository;
import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Fictional data for local try-out, only with the "demo" profile. */
@Component
@Profile("demo")
public class DemoData implements ApplicationRunner {
    private final PharmacyRepository pharmacies;
    private final MedicineRepository medicines;
    private final StockRepository stock;
    private final CourierRepository couriers;
    private final UserRepository users;
    private final AccountService accounts;
    private final String password;

    public DemoData(PharmacyRepository pharmacies, MedicineRepository medicines, StockRepository stock,
                    CourierRepository couriers, UserRepository users, AccountService accounts,
                    @Value("${app.demo.password}") String password) {
        this.pharmacies = pharmacies;
        this.medicines = medicines;
        this.stock = stock;
        this.couriers = couriers;
        this.users = users;
        this.accounts = accounts;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByEmail("admin@demo.test")) {
            return;
        }
        Pharmacy atlas = pharmacies.save(new Pharmacy("Pharmacie Atlas (demo)", "Casablanca", "Maarif", 33.5860, -7.6310, false));
        Pharmacy nour = pharmacies.save(new Pharmacy("Pharmacie Nour (demo)", "Casablanca", "Gauthier", 33.5920, -7.6260, true));
        Medicine paracetamol = medicines.save(new Medicine("Paracetamol 1g", false, false));
        Medicine antibiotic = medicines.save(new Medicine("Amoxicillin 500mg", true, false));
        Medicine insulin = medicines.save(new Medicine("Insulin pen", true, true));
        for (Pharmacy p : new Pharmacy[] {atlas, nour}) {
            stock.save(new StockItem(p.getId(), paracetamol, 50, new BigDecimal("14.00")));
            stock.save(new StockItem(p.getId(), antibiotic, 20, new BigDecimal("52.50")));
        }
        stock.save(new StockItem(nour.getId(), insulin, 5, new BigDecimal("120.00")));

        accounts.create("admin@demo.test", password, "Demo Admin", Role.ADMIN, null);
        accounts.create("patient@demo.test", password, "Demo Patient", Role.PATIENT, null);
        accounts.create("pharmacist@demo.test", password, "Demo Pharmacist", Role.PHARMACIST, nour.getId());
        Long courierId = accounts.create("courier@demo.test", password, "Demo Courier", Role.COURIER, null).getId();
        Courier courier = new Courier(courierId, true);
        courier.report(33.5900, -7.6300, true);
        couriers.save(courier);
    }
}
