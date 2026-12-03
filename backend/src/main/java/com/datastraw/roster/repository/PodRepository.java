package com.datastraw.roster.repository;

import com.datastraw.roster.domain.Pod;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PodRepository extends JpaRepository<Pod, Long> {
    @Override
    @EntityGraph(attributePaths = {"podLead"})
    Optional<Pod> findById(Long id);

    @Override
    @EntityGraph(attributePaths = {"podLead"})
    List<Pod> findAll();

    @EntityGraph(attributePaths = {"podLead"})
    Optional<Pod> findByName(String name);

    boolean existsByPodLeadId(Long podLeadId);
}
