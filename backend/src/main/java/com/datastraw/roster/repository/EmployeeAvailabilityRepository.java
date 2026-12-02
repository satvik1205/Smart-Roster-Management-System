package com.datastraw.roster.repository;

import com.datastraw.roster.domain.EmployeeAvailability;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmployeeAvailabilityRepository extends JpaRepository<EmployeeAvailability, Long> {
    Optional<EmployeeAvailability> findByEmployeeId(Long employeeId);
}
