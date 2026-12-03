package com.datastraw.roster.repository;

import com.datastraw.roster.domain.EmployeeAvailability;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface EmployeeAvailabilityRepository extends JpaRepository<EmployeeAvailability, Long> {
    @EntityGraph(attributePaths = {"employee", "weeklyOffDays"})
    Optional<EmployeeAvailability> findByEmployeeId(Long employeeId);

    @Query("""
            select distinct availability
            from EmployeeAvailability availability
            left join fetch availability.employee
            left join fetch availability.weeklyOffDays
            """)
    List<EmployeeAvailability> findAllWithDetails();
}
