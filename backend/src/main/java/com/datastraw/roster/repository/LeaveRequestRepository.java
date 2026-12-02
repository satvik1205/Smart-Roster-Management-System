package com.datastraw.roster.repository;

import com.datastraw.roster.domain.LeaveRequest;
import com.datastraw.roster.domain.LeaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {
    List<LeaveRequest> findAllByOrderByStartDateDesc();

    List<LeaveRequest> findAllByEmployeePodPodLeadIdOrderByStartDateDesc(Long podLeadId);

    List<LeaveRequest> findAllByEmployeeIdOrderByStartDateDesc(Long employeeId);

    @Query("""
            select lr
            from LeaveRequest lr
            where lr.employee.id = :employeeId
              and lr.status = :status
              and lr.startDate <= :endDate
              and lr.endDate >= :startDate
            order by lr.startDate asc
            """)
    List<LeaveRequest> findAllOverlappingForEmployee(@Param("employeeId") Long employeeId,
                                                     @Param("status") LeaveStatus status,
                                                     @Param("startDate") LocalDate startDate,
                                                     @Param("endDate") LocalDate endDate);

    @Query("""
            select count(lr) > 0
            from LeaveRequest lr
            where lr.employee.id = :employeeId
              and lr.status in :statuses
              and lr.startDate <= :endDate
              and lr.endDate >= :startDate
            """)
    boolean existsOverlapping(@Param("employeeId") Long employeeId,
                              @Param("startDate") LocalDate startDate,
                              @Param("endDate") LocalDate endDate,
                              @Param("statuses") Collection<LeaveStatus> statuses);

    @Query("""
            select lr
            from LeaveRequest lr
            where lr.status = :status
              and lr.startDate <= :endDate
              and lr.endDate >= :startDate
            order by lr.employee.id asc, lr.startDate asc
            """)
    List<LeaveRequest> findAllOverlapping(@Param("status") LeaveStatus status,
                                          @Param("startDate") LocalDate startDate,
                                          @Param("endDate") LocalDate endDate);
}
