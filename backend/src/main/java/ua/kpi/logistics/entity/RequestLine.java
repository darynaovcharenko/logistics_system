package ua.kpi.logistics.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
public class RequestLine {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private SupplyRequest request;

    @ManyToOne(optional = false)
    private Item item;

    private double quantity;
}
