package com.datastraw.roster.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "roster_entries", indexes = {
        @Index(name = "idx_roster_entry_date", columnList = "work_date"),
        @Index(name = "idx_roster_entry_brand_process_date", columnList = "brand_id, process_id, work_date"),
        @Index(name = "idx_roster_entry_employee_date", columnList = "employee_id, work_date")
})
@Getter
@Setter
@NoArgsConstructor
public class RosterEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_roster_entry_employee"))
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "brand_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_roster_entry_brand"))
    private Brand brand;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "process_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_roster_entry_process"))
    private ProcessEntity process;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(nullable = false)
    private boolean published = false;

    @Column(name = "generated_at", nullable = false, updatable = false)
    private Instant generatedAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "override_reason", length = 500)
    private String overrideReason;

    @Column(name = "last_edited_at")
    private Instant lastEditedAt;

    @Column(name = "last_edited_by", length = 160)
    private String lastEditedBy;

    public RosterEntry(Employee employee, Brand brand, ProcessEntity process, LocalDate workDate,
                       boolean published, Instant generatedAt) {
        this.employee = employee;
        this.brand = brand;
        this.process = process;
        this.workDate = workDate;
        this.published = published;
        this.generatedAt = generatedAt;
    }
}
