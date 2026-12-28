package dev.pickupmate;

import jakarta.persistence.*;

@Entity
@Table(name = "demo_pickups")
public class Pickup {
    enum Status { PENDING, ASSIGNED }

    @Id long id;
    String material;
    String zone;
    double latitude;
    double longitude;
    @Enumerated(EnumType.STRING) Status status;
    String driver;
    Double distanceKm;
}
