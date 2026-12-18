package ua.kpi.logistics.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
public class Report {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String filename;

    @Column(unique = true)
    private String sha256;          // для пошуку дублікатів

    private String uploadedBy;

    @ManyToOne
    private MilitaryUnit unit;

    @Column(columnDefinition = "text")
    private String rawText;         // оригінальний текст

    // результат структуризації (jsonb)
    @Column(columnDefinition = "jsonb")
    private String structuredJson;

    private String method;          // csv / rules / llm
    private Double confidence;
    private String status;          // VALIDATED, QUARANTINE, REJECTED

    @Column(columnDefinition = "text")
    private String errors;          // причини карантину

    private LocalDateTime createdAt;
}
