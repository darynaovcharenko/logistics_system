package ua.kpi.logistics.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

// інтенсивність за напрямком і добою
@Entity
@Getter
@Setter
public class IntensityIndex {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String direction;
    private LocalDate day;
    private double idxValue;
}
