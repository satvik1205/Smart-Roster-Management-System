package com.datastraw.roster.repository;

import com.datastraw.roster.domain.Employee;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    @Override
    @EntityGraph(attributePaths = {"user", "pod"})
    Optional<Employee> findById(Long id);

    @EntityGraph(attributePaths = {"user", "pod"})
    @Query("select e from Employee e")
    List<Employee> findAllWithDetails();

    @EntityGraph(attributePaths = {"user", "pod"})
    List<Employee> findAllByOrderByNameAsc();

    @EntityGraph(attributePaths = {"user", "pod"})
    List<Employee> findAllByPodIdOrderByNameAsc(Long podId);

    @EntityGraph(attributePaths = {"user", "pod"})
    List<Employee> findAllByPodPodLeadIdOrderByNameAsc(Long podLeadId);

    @EntityGraph(attributePaths = {"user", "pod"})
    Optional<Employee> findByUserId(Long userId);

    boolean existsByUserId(Long userId);
}
