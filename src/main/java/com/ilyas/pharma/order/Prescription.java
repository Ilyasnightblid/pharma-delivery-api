package com.ilyas.pharma.order;

import jakarta.persistence.*;

@Entity
public class Prescription {
    @Id
    private Long orderId;
    private String contentType;
    private byte[] data;

    protected Prescription() {}

    public Prescription(Long orderId, String contentType, byte[] data) {
        this.orderId = orderId;
        this.contentType = contentType;
        this.data = data;
    }

    public String getContentType() { return contentType; }
    public byte[] getData() { return data; }
}
