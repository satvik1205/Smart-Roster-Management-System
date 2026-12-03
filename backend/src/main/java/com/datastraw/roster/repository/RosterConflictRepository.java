package com.datastraw.roster.repository;

import com.datastraw.roster.domain.ConflictSeverity;
import com.datastraw.roster.domain.RosterConflict;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RosterConflictRepository extends JpaRepository<RosterConflict, Long> {
    @Override
    @EntityGraph(attributePaths = {"brand", "process", "employee"})
    Optional<RosterConflict> findById(Long id);

    @EntityGraph(attributePaths = {"brand", "process", "employee"})
    List<RosterConflict> findAllByWorkDateBetween(LocalDate startDate, LocalDate endDate);

    @EntityGraph(attributePaths = {"brand", "process", "employee"})
    List<RosterConflict> findAllByWorkDateIn(Collection<LocalDate> workDates);

    void deleteAllByWorkDateBetween(LocalDate startDate, LocalDate endDate);

    void deleteAllByWorkDateIn(Collection<LocalDate> workDates);

    long countByWorkDateBetween(LocalDate startDate, LocalDate endDate);

    long countByWorkDateBetweenAndSeverity(LocalDate startDate, LocalDate endDate,
                                           ConflictSeverity severity);
}
