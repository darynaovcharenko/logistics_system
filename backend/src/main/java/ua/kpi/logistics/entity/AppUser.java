package ua.kpi.logistics.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
public class AppUser {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    private String passwordHash;
    private String fullName;

    @Enumerated(EnumType.STRING)
    private Role role;

    @ManyToOne
    private MilitaryUnit unit;
}
