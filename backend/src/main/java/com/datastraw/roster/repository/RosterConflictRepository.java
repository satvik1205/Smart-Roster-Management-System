package com.datastraw.roster.repository;

import com.datastraw.roster.domain.ConflictSeverity;
import com.datastraw.roster.domain.RosterConflict;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface RosterConflictRepository extends JpaRepository<RosterConflict, Long> {
    List<RosterConflict> findAllByWorkDateBetween(LocalDate startDate, LocalDate endDate);

    List<RosterConflict> findAllByWorkDateIn(Collection<LocalDate> workDates);

    void deleteAllByWorkDateBetween(LocalDate startDate, LocalDate endDate);

    void deleteAllByWorkDateIn(Collection<LocalDate> workDates);

    long countByWorkDateBetween(LocalDate startDate, LocalDate endDate);

    long countByWorkDateBetweenAndSeverity(LocalDate startDate, LocalDate endDate,
                                           ConflictSeverity severity);
}
