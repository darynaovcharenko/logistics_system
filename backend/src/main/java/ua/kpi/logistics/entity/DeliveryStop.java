package ua.kpi.logistics.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
public class DeliveryStop {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Delivery delivery;

    private int seqNo;   // порядковий номер зупинки в маршруті

    @ManyToOne(optional = false)
    private MilitaryUnit unit;

    @OneToMany(mappedBy = "stop", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DeliveryLine> lines = new ArrayList<>();
}
