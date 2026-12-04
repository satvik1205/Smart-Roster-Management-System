package com.datastraw.roster.repository;

import com.datastraw.roster.domain.RosterEntry;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RosterEntryRepository extends JpaRepository<RosterEntry, Long> {
    @Override
    @EntityGraph(attributePaths = {"employee", "employee.pod", "brand", "process"})
    Optional<RosterEntry> findById(Long id);

    @EntityGraph(attributePaths = {"employee", "employee.pod", "brand", "process"})
    List<RosterEntry> findAllByWorkDateBetween(LocalDate startDate, LocalDate endDate);

    void deleteAllByWorkDateBetween(LocalDate startDate, LocalDate endDate);

    boolean existsByEmployeeIdAndWorkDate(Long employeeId, LocalDate workDate);

    boolean existsByEmployeeIdAndWorkDateAndIdNot(Long employeeId, LocalDate workDate, Long id);

    @EntityGraph(attributePaths = {"employee", "employee.pod", "brand", "process"})
    List<RosterEntry> findAllByEmployeeIdAndWorkDateAndIdNot(Long employeeId, LocalDate workDate,
                                                             Long id);

    boolean existsByBrandIdAndProcessIdAndWorkDate(Long brandId, Long processId, LocalDate workDate);

    @EntityGraph(attributePaths = {"employee", "employee.pod", "brand", "process"})
    List<RosterEntry> findAllByEmployeeIdAndWorkDateBetween(Long employeeId,
                                                             LocalDate startDate,
                                                             LocalDate endDate);
}
