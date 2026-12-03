package com.datastraw.roster.repository;

import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.dto.EmployeeListProjection;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    /**
     * Lean, single-query projection for the employee list. Only the columns the
     * ledger renders are selected, so no entity graph is hydrated.
     */
    @Query("""
            select e.id as id,
                   e.user.id as userId,
                   e.user.email as email,
                   e.pod.id as podId,
                   e.pod.name as podName,
                   e.name as name,
                   e.active as active
            from Employee e
            order by e.name asc
            """)
    List<EmployeeListProjection> findLeanAll();

    @Query("""
            select e.id as id,
                   e.user.id as userId,
                   e.user.email as email,
                   e.pod.id as podId,
                   e.pod.name as podName,
                   e.name as name,
                   e.active as active
            from Employee e
            where e.pod.podLead.id = :podLeadId
            order by e.name asc
            """)
    List<EmployeeListProjection> findLeanByPodLeadId(@Param("podLeadId") Long podLeadId);

    @Query("""
            select e.id as id,
                   e.user.id as userId,
                   e.user.email as email,
                   e.pod.id as podId,
                   e.pod.name as podName,
                   e.name as name,
                   e.active as active
            from Employee e
            where e.user.id = :userId
            order by e.name asc
            """)
    List<EmployeeListProjection> findLeanByUserId(@Param("userId") Long userId);

    boolean existsByUserId(Long userId);
}
