package com.datastraw.roster.repository;

import com.datastraw.roster.domain.Assignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
    List<Assignment> findAllByEmployeeId(Long employeeId);

    List<Assignment> findAllByEmployeePodId(Long podId);

    List<Assignment> findAllByEmployeePodPodLeadId(Long podLeadId);

    List<Assignment> findAllByBrandId(Long brandId);

    boolean existsByEmployeeIdAndBrandIdAndProcessId(Long employeeId, Long brandId, Long processId);
}
