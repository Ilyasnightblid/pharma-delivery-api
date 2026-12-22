package com.ilyas.pharma.order;

import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

/** Name and price are copied at order time so later catalog changes do not rewrite history. */
@Embeddable
public record OrderLine(Long medicineId, String medicineName, int quantity, BigDecimal unitPrice) {}
