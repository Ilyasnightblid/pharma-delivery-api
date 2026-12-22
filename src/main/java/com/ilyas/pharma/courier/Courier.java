package com.ilyas.pharma.courier;

import jakarta.persistence.*;

@Entity
public class Courier {
    /** Same id as the user account. */
    @Id
    private Long id;
    private double latitude;
    private double longitude;
    private boolean coolBag;
    private boolean available;

    protected Courier() {}

    public Courier(Long id, boolean coolBag) {
        this.id = id;
        this.coolBag = coolBag;
    }

    public void report(double latitude, double longitude, boolean available) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.available = available;
    }

    public void setAvailable(boolean available) { this.available = available; }

    public Long getId() { return id; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public boolean isCoolBag() { return coolBag; }
    public boolean isAvailable() { return available; }
}
