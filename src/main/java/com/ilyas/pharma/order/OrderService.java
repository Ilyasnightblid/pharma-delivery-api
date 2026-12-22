package com.ilyas.pharma.order;

import com.ilyas.pharma.common.ApiException;
import com.ilyas.pharma.common.Geo;
import com.ilyas.pharma.pharmacy.Medicine;
import com.ilyas.pharma.pharmacy.Pharmacy;
import com.ilyas.pharma.pharmacy.PharmacyRepository;
import com.ilyas.pharma.pharmacy.StockItem;
import com.ilyas.pharma.pharmacy.StockRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {
    static final double MAX_DELIVERY_KM = 15;
    private static final SecureRandom RANDOM = new SecureRandom();

    public record Item(Long medicineId, int quantity) {}

    private final OrderRepository orders;
    private final PharmacyRepository pharmacies;
    private final StockRepository stock;
    private final PrescriptionRepository prescriptions;

    public OrderService(OrderRepository orders, PharmacyRepository pharmacies, StockRepository stock,
                        PrescriptionRepository prescriptions) {
        this.orders = orders;
        this.pharmacies = pharmacies;
        this.stock = stock;
        this.prescriptions = prescriptions;
    }

    /** Creates the order and reserves stock in one transaction: any failure rolls everything back. */
    @Transactional
    public Order place(Long patientId, Long pharmacyId, String address, double lat, double lon, List<Item> items) {
        Pharmacy pharmacy = pharmacies.findById(pharmacyId).orElseThrow(() -> ApiException.notFound("Pharmacy"));
        double distance = Geo.distanceKm(lat, lon, pharmacy.getLatitude(), pharmacy.getLongitude());
        if (distance > MAX_DELIVERY_KM) {
            throw ApiException.badRequest("Address is more than " + (int) MAX_DELIVERY_KM + " km from the pharmacy");
        }

        // Merge duplicate lines and lock rows in a stable order to avoid deadlocks.
        Map<Long, Integer> quantities = items.stream()
                .collect(Collectors.toMap(Item::medicineId, Item::quantity, Integer::sum));
        List<OrderLine> lines = new ArrayList<>();
        boolean prescription = false;
        boolean coldChain = false;
        for (var entry : quantities.entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()) {
            StockItem item = stock.findByPharmacyIdAndMedicineId(pharmacyId, entry.getKey())
                    .orElseThrow(() -> ApiException.conflict("Medicine " + entry.getKey() + " is not sold here"));
            Medicine medicine = item.getMedicine();
            if (stock.reserve(pharmacyId, medicine.getId(), entry.getValue()) == 0) {
                throw ApiException.conflict("Not enough stock for " + medicine.getName());
            }
            prescription |= medicine.isPrescriptionRequired();
            coldChain |= medicine.isColdChain();
            lines.add(new OrderLine(medicine.getId(), medicine.getName(), entry.getValue(), item.getPrice()));
        }

        return orders.save(new Order(patientId, pharmacyId, address, lat, lon, lines, prescription, coldChain,
                deliveryFee(distance), "%06d".formatted(RANDOM.nextInt(1_000_000))));
    }

    /** 10 MAD base, plus 3 MAD per kilometre beyond the second. */
    static BigDecimal deliveryFee(double distanceKm) {
        double extra = Math.max(0, distanceKm - 2) * 3;
        return BigDecimal.valueOf(10 + extra).setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional
    public Order attachPrescription(Long patientId, Long orderId, byte[] file) {
        Order order = ownedByPatient(patientId, orderId);
        String type = FileTypes.detect(file)
                .orElseThrow(() -> ApiException.badRequest("Only PDF, PNG or JPEG files are accepted"));
        order.moveTo(OrderStatus.AWAITING_REVIEW);
        prescriptions.save(new Prescription(orderId, type, file));
        return order;
    }

    @Transactional
    public Order cancel(Long patientId, Long orderId) {
        Order order = ownedByPatient(patientId, orderId);
        order.moveTo(OrderStatus.CANCELLED);
        releaseStock(order);
        return order;
    }

    @Transactional
    public Order reject(Long pharmacyId, Long orderId, String reason) {
        Order order = ownedByPharmacy(pharmacyId, orderId);
        order.reject(reason);
        releaseStock(order);
        return order;
    }

    @Transactional(readOnly = true)
    public Order ownedByPatient(Long patientId, Long orderId) {
        // 404 rather than 403: do not reveal that someone else's order exists.
        return orders.findById(orderId).filter(o -> o.getPatientId().equals(patientId))
                .orElseThrow(() -> ApiException.notFound("Order"));
    }

    @Transactional(readOnly = true)
    public Order ownedByPharmacy(Long pharmacyId, Long orderId) {
        return orders.findById(orderId).filter(o -> o.getPharmacyId().equals(pharmacyId))
                .orElseThrow(() -> ApiException.notFound("Order"));
    }

    private void releaseStock(Order order) {
        order.getLines().stream()
                .sorted(Comparator.comparing(OrderLine::medicineId))
                .forEach(l -> stock.release(order.getPharmacyId(), l.medicineId(), l.quantity()));
    }
}
