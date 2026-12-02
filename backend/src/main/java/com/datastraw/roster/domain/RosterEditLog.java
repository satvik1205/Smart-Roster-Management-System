package com.datastraw.roster.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Immutable audit trail for manual roster edits. Ids and names are copied onto
 * the row so the record survives regeneration, reassignment or soft deletion.
 */
@Entity
@Table(name = "roster_edit_logs", indexes = {
        @Index(name = "idx_roster_edit_log_entry", columnList = "entry_id"),
        @Index(name = "idx_roster_edit_log_date", columnList = "work_date"),
        @Index(name = "idx_roster_edit_log_edited_at", columnList = "edited_at")
})
@Getter
@Setter
@NoArgsConstructor
public class RosterEditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entry_id", nullable = false)
    private Long entryId;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(name = "previous_employee_id", nullable = false)
    private Long previousEmployeeId;

    @Column(name = "previous_employee_name", nullable = false, length = 120)
    private String previousEmployeeName;

    @Column(name = "new_employee_id", nullable = false)
    private Long newEmployeeId;

    @Column(name = "new_employee_name", nullable = false, length = 120)
    private String newEmployeeName;

    @Column(name = "brand_id", nullable = false)
    private Long brandId;

    @Column(name = "brand_name", nullable = false, length = 80)
    private String brandName;

    @Column(name = "process_id", nullable = false)
    private Long processId;

    @Column(name = "process_name", nullable = false, length = 20)
    private String processName;

    @Column(name = "override_reason", nullable = false, length = 500)
    private String overrideReason;

    @Column(name = "edited_by_user_id", nullable = false)
    private Long editedByUserId;

    @Column(name = "edited_by_email", nullable = false, length = 160)
    private String editedByEmail;

    @Column(name = "edited_at", nullable = false, updatable = false)
    private Instant editedAt;

    public RosterEditLog(Long entryId, LocalDate workDate,
                         Employee previousEmployee, Employee newEmployee,
                         Brand brand, ProcessEntity process,
                         String overrideReason, Long editedByUserId, String editedByEmail,
                         Instant editedAt) {
        this.entryId = entryId;
        this.workDate = workDate;
        this.previousEmployeeId = previousEmployee.getId();
        this.previousEmployeeName = previousEmployee.getName();
        this.newEmployeeId = newEmployee.getId();
        this.newEmployeeName = newEmployee.getName();
        this.brandId = brand.getId();
        this.brandName = brand.getName();
        this.processId = process.getId();
        this.processName = process.getName().name();
        this.overrideReason = overrideReason;
        this.editedByUserId = editedByUserId;
        this.editedByEmail = editedByEmail;
        this.editedAt = editedAt;
    }
}
