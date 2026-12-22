package com.ilyas.pharma.pharmacy;

import com.ilyas.pharma.common.ApiException;
import com.ilyas.pharma.common.Geo;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Public, read-only: find a medicine and a nearby pharmacy that has it. */
@RestController
@RequestMapping("/api")
public class CatalogController {
    public record NearbyPharmacy(Long id, String name, String city, String address, boolean onDuty, double distanceKm) {}
    public record StockView(Long medicineId, String name, boolean prescriptionRequired, boolean coldChain,
                            int quantity, BigDecimal price) {
        public static StockView of(StockItem s) {
            Medicine m = s.getMedicine();
            return new StockView(m.getId(), m.getName(), m.isPrescriptionRequired(), m.isColdChain(),
                    s.getQuantity(), s.getPrice());
        }
    }

    private final PharmacyRepository pharmacies;
    private final MedicineRepository medicines;
    private final StockRepository stock;

    public CatalogController(PharmacyRepository pharmacies, MedicineRepository medicines, StockRepository stock) {
        this.pharmacies = pharmacies;
        this.medicines = medicines;
        this.stock = stock;
    }

    @GetMapping("/medicines")
    public List<Medicine> medicines(@RequestParam(defaultValue = "") String q) {
        return medicines.findTop50ByNameContainingIgnoreCaseOrderByName(q);
    }

    @GetMapping("/pharmacies/nearby")
    public List<NearbyPharmacy> nearby(@RequestParam double lat, @RequestParam double lon,
                                       @RequestParam(defaultValue = "5") double radiusKm,
                                       @RequestParam(defaultValue = "false") boolean onDutyOnly,
                                       @RequestParam(required = false) Long medicineId) {
        if (Math.abs(lat) > 90 || Math.abs(lon) > 180 || radiusKm <= 0 || radiusKm > 50) {
            throw ApiException.badRequest("Invalid coordinates or radius (max 50 km)");
        }
        Set<Long> withStock = medicineId == null ? null : new HashSet<>(stock.pharmaciesWithStock(medicineId));
        // In-memory filtering is enough at city scale; PostGIS would be the next step.
        return pharmacies.findAll().stream()
                .filter(p -> !onDutyOnly || p.isOnDuty())
                .filter(p -> withStock == null || withStock.contains(p.getId()))
                .map(p -> new NearbyPharmacy(p.getId(), p.getName(), p.getCity(), p.getAddress(), p.isOnDuty(),
                        Math.round(Geo.distanceKm(lat, lon, p.getLatitude(), p.getLongitude()) * 100) / 100.0))
                .filter(p -> p.distanceKm() <= radiusKm)
                .sorted(Comparator.comparingDouble(NearbyPharmacy::distanceKm))
                .toList();
    }

    @GetMapping("/pharmacies/{id}/stock")
    @Transactional(readOnly = true)
    public List<StockView> stock(@PathVariable Long id) {
        if (!pharmacies.existsById(id)) {
            throw ApiException.notFound("Pharmacy");
        }
        return stock.findByPharmacyIdOrderById(id).stream().map(StockView::of).toList();
    }
}
