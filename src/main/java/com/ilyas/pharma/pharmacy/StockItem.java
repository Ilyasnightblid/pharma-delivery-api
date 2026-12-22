package com.ilyas.pharma.pharmacy;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
public class StockItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long pharmacyId;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Medicine medicine;
    private int quantity;
    private BigDecimal price;

    protected StockItem() {}

    public StockItem(Long pharmacyId, Medicine medicine, int quantity, BigDecimal price) {
        this.pharmacyId = pharmacyId;
        this.medicine = medicine;
        this.quantity = quantity;
        this.price = price;
    }

    public void update(int quantity, BigDecimal price) {
        this.quantity = quantity;
        this.price = price;
    }

    public Long getPharmacyId() { return pharmacyId; }
    public Medicine getMedicine() { return medicine; }
    public int getQuantity() { return quantity; }
    public BigDecimal getPrice() { return price; }
}
