package com.ilyas.pharma.pharmacy;

import jakarta.persistence.*;

@Entity
public class Medicine {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private boolean prescriptionRequired;
    /** Must be transported in an insulated bag (insulin, some vaccines). */
    private boolean coldChain;

    protected Medicine() {}

    public Medicine(String name, boolean prescriptionRequired, boolean coldChain) {
        this.name = name;
        this.prescriptionRequired = prescriptionRequired;
        this.coldChain = coldChain;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public boolean isPrescriptionRequired() { return prescriptionRequired; }
    public boolean isColdChain() { return coldChain; }
}
