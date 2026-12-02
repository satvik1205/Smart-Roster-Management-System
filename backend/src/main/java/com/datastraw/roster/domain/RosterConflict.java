package com.datastraw.roster.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "roster_conflicts", indexes = {
        @Index(name = "idx_roster_conflict_date", columnList = "work_date"),
        @Index(name = "idx_roster_conflict_severity", columnList = "severity")
})
@Getter
@Setter
@NoArgsConstructor
public class RosterConflict {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ConflictType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ConflictSeverity severity;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "brand_id", foreignKey = @ForeignKey(name = "fk_roster_conflict_brand"))
    private Brand brand;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "process_id", foreignKey = @ForeignKey(name = "fk_roster_conflict_process"))
    private ProcessEntity process;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", foreignKey = @ForeignKey(name = "fk_roster_conflict_employee"))
    private Employee employee;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public RosterConflict(ConflictType type, LocalDate workDate, Brand brand, ProcessEntity process,
                          Employee employee, String message, Instant createdAt) {
        this.type = type;
        this.severity = type.getSeverity();
        this.workDate = workDate;
        this.brand = brand;
        this.process = process;
        this.employee = employee;
        this.message = message;
        this.createdAt = createdAt;
    }
}
