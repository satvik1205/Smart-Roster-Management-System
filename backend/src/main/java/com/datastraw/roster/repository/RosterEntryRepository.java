package com.datastraw.roster.repository;

import com.datastraw.roster.domain.RosterEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface RosterEntryRepository extends JpaRepository<RosterEntry, Long> {
    List<RosterEntry> findAllByWorkDateBetween(LocalDate startDate, LocalDate endDate);

    void deleteAllByWorkDateBetween(LocalDate startDate, LocalDate endDate);

    boolean existsByEmployeeIdAndWorkDate(Long employeeId, LocalDate workDate);

    boolean existsByEmployeeIdAndWorkDateAndIdNot(Long employeeId, LocalDate workDate, Long id);

    boolean existsByBrandIdAndProcessIdAndWorkDate(Long brandId, Long processId, LocalDate workDate);

    List<RosterEntry> findAllByEmployeeIdAndWorkDateBetween(Long employeeId,
                                                             LocalDate startDate,
                                                             LocalDate endDate);
}
