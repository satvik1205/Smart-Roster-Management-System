package com.datastraw.roster.repository;

import com.datastraw.roster.domain.RosterEditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RosterEditLogRepository extends JpaRepository<RosterEditLog, Long> {
    List<RosterEditLog> findAllByOrderByEditedAtDesc();

    List<RosterEditLog> findAllByEntryIdOrderByEditedAtDesc(Long entryId);
}
