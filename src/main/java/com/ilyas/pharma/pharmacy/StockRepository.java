package com.ilyas.pharma.pharmacy;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface StockRepository extends JpaRepository<StockItem, Long> {

    Optional<StockItem> findByPharmacyIdAndMedicineId(Long pharmacyId, Long medicineId);

    @EntityGraph(attributePaths = "medicine")
    List<StockItem> findByPharmacyIdOrderById(Long pharmacyId);

    @Query("select s.pharmacyId from StockItem s where s.medicine.id = :medicineId and s.quantity > 0")
    List<Long> pharmaciesWithStock(Long medicineId);

    /**
     * Atomic reservation: the check and the decrement happen in one SQL statement, so two
     * concurrent orders cannot both take the last box. Returns 0 when stock is insufficient.
     */
    @Modifying
    @Query("update StockItem s set s.quantity = s.quantity - :quantity "
            + "where s.pharmacyId = :pharmacyId and s.medicine.id = :medicineId and s.quantity >= :quantity")
    int reserve(Long pharmacyId, Long medicineId, int quantity);

    @Modifying
    @Query("update StockItem s set s.quantity = s.quantity + :quantity "
            + "where s.pharmacyId = :pharmacyId and s.medicine.id = :medicineId")
    int release(Long pharmacyId, Long medicineId, int quantity);
}
