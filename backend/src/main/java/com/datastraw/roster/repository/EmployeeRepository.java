package com.datastraw.roster.repository;

import com.datastraw.roster.domain.Employee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    List<Employee> findAllByOrderByNameAsc();

    List<Employee> findAllByPodIdOrderByNameAsc(Long podId);

    List<Employee> findAllByPodPodLeadIdOrderByNameAsc(Long podLeadId);

    Optional<Employee> findByUserId(Long userId);

    boolean existsByUserId(Long userId);
}
