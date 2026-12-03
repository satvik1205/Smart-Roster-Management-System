package com.datastraw.roster.repository;

import com.datastraw.roster.domain.Assignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
    @Override
    @EntityGraph(attributePaths = {"employee", "employee.pod", "brand", "process"})
    Optional<Assignment> findById(Long id);

    @Override
    @EntityGraph(attributePaths = {"employee", "employee.pod", "brand", "process"})
    List<Assignment> findAll();

    @EntityGraph(attributePaths = {"employee", "employee.pod", "brand", "process"})
    List<Assignment> findAllByEmployeeId(Long employeeId);

    @EntityGraph(attributePaths = {"employee", "employee.pod", "brand", "process"})
    List<Assignment> findAllByEmployeePodId(Long podId);

    @EntityGraph(attributePaths = {"employee", "employee.pod", "brand", "process"})
    List<Assignment> findAllByEmployeePodPodLeadId(Long podLeadId);

    @EntityGraph(attributePaths = {"employee", "employee.pod", "brand", "process"})
    List<Assignment> findAllByBrandId(Long brandId);

    boolean existsByEmployeeIdAndBrandIdAndProcessId(Long employeeId, Long brandId, Long processId);
}
