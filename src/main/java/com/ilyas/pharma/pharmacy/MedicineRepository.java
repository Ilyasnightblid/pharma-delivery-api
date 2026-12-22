package com.ilyas.pharma.pharmacy;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicineRepository extends JpaRepository<Medicine, Long> {
    List<Medicine> findTop50ByNameContainingIgnoreCaseOrderByName(String name);
}
