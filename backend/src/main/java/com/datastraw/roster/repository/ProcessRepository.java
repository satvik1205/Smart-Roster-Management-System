package com.datastraw.roster.repository;

import com.datastraw.roster.domain.ProcessEntity;
import com.datastraw.roster.domain.ProcessType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProcessRepository extends JpaRepository<ProcessEntity, Long> {
    Optional<ProcessEntity> findByName(ProcessType name);

    boolean existsByName(ProcessType name);
}
