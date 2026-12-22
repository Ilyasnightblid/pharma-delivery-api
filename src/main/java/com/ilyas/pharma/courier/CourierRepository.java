package com.ilyas.pharma.courier;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CourierRepository extends JpaRepository<Courier, Long> {
    List<Courier> findByAvailableTrue();

    /** Succeeds for only one caller, so a courier cannot receive two orders at once. */
    @Modifying(flushAutomatically = true)
    @Query("update Courier c set c.available = false where c.id = :id and c.available = true")
    int claim(Long id);
}
