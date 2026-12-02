package com.datastraw.roster.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.DayOfWeek;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "employee_availability", uniqueConstraints = @UniqueConstraint(
        name = "uk_employee_availability_employee",
        columnNames = {"employee_id"}))
@Getter
@Setter
@NoArgsConstructor
public class EmployeeAvailability {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_availability_employee"))
    private Employee employee;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "employee_weekly_off_days",
            joinColumns = @JoinColumn(name = "availability_id",
                    foreignKey = @ForeignKey(name = "fk_weekly_off_availability")))
    @Column(name = "weekday", nullable = false, length = 12)
    @Enumerated(EnumType.STRING)
    private Set<DayOfWeek> weeklyOffDays = new HashSet<>();

    public EmployeeAvailability(Employee employee) {
        this.employee = employee;
    }
}
