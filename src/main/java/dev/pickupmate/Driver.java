package dev.pickupmate;

import jakarta.persistence.*;

@Entity
@Table(name = "demo_drivers")
public class Driver {
    @Id long id;
    String label;
    double latitude;
    double longitude;
    boolean available;
}
