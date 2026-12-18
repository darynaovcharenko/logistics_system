package ua.kpi.logistics.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

// зона підвищеного ризику
@Entity
@Getter
@Setter
public class RiskZone {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private double lat;
    private double lon;
    private double radiusKm;
    private double weight;    
}
