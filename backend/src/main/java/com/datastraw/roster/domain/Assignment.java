package com.datastraw.roster.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "assignments", uniqueConstraints = @UniqueConstraint(
        name = "uk_assignment_emp_brand_process",
        columnNames = {"employee_id", "brand_id", "process_id"}), indexes = {
        @Index(name = "idx_assignment_brand", columnList = "brand_id"),
        @Index(name = "idx_assignment_employee", columnList = "employee_id"),
        @Index(name = "idx_assignment_brand_process", columnList = "brand_id, process_id")
})
@Getter
@Setter
@NoArgsConstructor
public class Assignment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, foreignKey = @ForeignKey(name = "fk_assignment_employee"))
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "brand_id", nullable = false, foreignKey = @ForeignKey(name = "fk_assignment_brand"))
    private Brand brand;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "process_id", nullable = false, foreignKey = @ForeignKey(name = "fk_assignment_process"))
    private ProcessEntity process;

    public Assignment(Employee employee, Brand brand, ProcessEntity process) {
        this.employee = employee;
        this.brand = brand;
        this.process = process;
    }
}
