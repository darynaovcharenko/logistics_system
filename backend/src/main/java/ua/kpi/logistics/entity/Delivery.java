package ua.kpi.logistics.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
public class Delivery {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Depot depot;

    private String status;

    private double distanceKm;
    private String solver;
    private double deliveredShare;   // яка частина вантажу вже доставлена 
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "delivery", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("seqNo")
    private List<DeliveryStop> stops = new ArrayList<>();
}
