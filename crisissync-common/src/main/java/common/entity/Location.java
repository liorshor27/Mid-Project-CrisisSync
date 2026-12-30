package common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serial;
import java.io.Serializable;

/**
 * A geographic location (event location or resource location).
 */
// Implements Serializable so Location objects can be transmitted over the network
// Embeddable: stored as columns inside the row of the owning entity, not in a table of its own
@Embeddable
public class Location implements Serializable {

    // Ensures compatibility during object serialization/deserialization across versions
    @Serial
    private static final long serialVersionUID = 1L;

    // Average radius of the Earth in kilometers, used for distance calculations
    private static final double EARTH_RADIUS_KM = 6371.0;

    // Coordinates and human-readable address (no setters; not final because Hibernate fills the fields)
    @Column(name = "latitude", columnDefinition = "decimal(9,6)")
    private double latitude;
    @Column(name = "longitude", columnDefinition = "decimal(9,6)")
    private double longitude;
    @Column(name = "address")
    private String address;

    // Required by Hibernate
    protected Location() {
    }

    // Initializes the geographic coordinates and address
    public Location(double latitude, double longitude, String address) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.address = address;
    }

    /**
     * Great-circle distance in kilometers (haversine formula).
     */
    public double distanceTo(Location other) {
        // Convert latitude and longitude differences from degrees to radians
        double dLat = Math.toRadians(other.latitude - latitude);
        double dLon = Math.toRadians(other.longitude - longitude);

        // Apply the haversine formula to compute the shortest distance over the Earth's surface
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(latitude)) * Math.cos(Math.toRadians(other.latitude))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);

        return 2 * EARTH_RADIUS_KM * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    // Read-only getters (no setters because this is an immutable value object)
    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public String getAddress() {
        return address;
    }
}