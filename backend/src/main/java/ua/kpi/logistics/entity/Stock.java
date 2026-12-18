package ua.kpi.logistics.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"unit_id", "item_id"}))
public class Stock {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private MilitaryUnit unit;

    @ManyToOne(optional = false)
    private Item item;

    private double quantity;
    private LocalDateTime updatedAt;
}
