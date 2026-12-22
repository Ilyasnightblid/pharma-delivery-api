package com.ilyas.pharma.pharmacy;

import jakarta.persistence.*;

@Entity
public class Pharmacy {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String city;
    private String address;
    private double latitude;
    private double longitude;
    /** "Pharmacie de garde": open nights, weekends and holidays. */
    private boolean onDuty;

    protected Pharmacy() {}

    public Pharmacy(String name, String city, String address, double latitude, double longitude, boolean onDuty) {
        this.name = name;
        this.city = city;
        this.address = address;
        this.latitude = latitude;
        this.longitude = longitude;
        this.onDuty = onDuty;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCity() { return city; }
    public String getAddress() { return address; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public boolean isOnDuty() { return onDuty; }
    public void setOnDuty(boolean onDuty) { this.onDuty = onDuty; }
}
