package com.datastraw.roster.service;

import com.datastraw.roster.domain.AppUser;
import com.datastraw.roster.domain.Pod;
import com.datastraw.roster.domain.Role;
import com.datastraw.roster.dto.PodDto;
import com.datastraw.roster.dto.PodRequest;
import com.datastraw.roster.repository.AppUserRepository;
import com.datastraw.roster.repository.PodRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PodService {
    private final PodRepository podRepository;
    private final AppUserRepository userRepository;
    private final AccessGuard accessGuard;

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "pods", key = "'all'")
    public List<PodDto> list(AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        return podRepository.findAll().stream()
                .sorted(Comparator.comparing(Pod::getName))
                .map(PodDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PodDto get(Long id, AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        return PodDto.from(find(id));
    }

    @Transactional
    @CacheEvict(cacheNames = "pods", allEntries = true)
    public PodDto create(PodRequest request, AuthPrincipal current) {
        accessGuard.requirePodWrite(current);
        String name = request.name().trim();
        if (podRepository.findByName(name).isPresent()) {
            throw ApiException.conflict("POD_EXISTS", "A pod with this name already exists");
        }
        AppUser lead = requirePodLead(request.podLeadId());
        if (podRepository.existsByPodLeadId(lead.getId())) {
            throw ApiException.conflict("POD_LEAD_ASSIGNED", "This pod lead already leads a pod");
        }
        Pod pod = podRepository.save(new Pod(name, lead));
        return PodDto.from(pod);
    }

    @Transactional
    @CacheEvict(cacheNames = "pods", allEntries = true)
    public PodDto update(Long id, PodRequest request, AuthPrincipal current) {
        accessGuard.requirePodWrite(current);
        Pod pod = find(id);
        String name = request.name().trim();
        podRepository.findByName(name)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw ApiException.conflict("POD_EXISTS", "A pod with this name already exists");
                });
        AppUser lead = requirePodLead(request.podLeadId());
        if (!lead.getId().equals(pod.getPodLead().getId())
                && podRepository.existsByPodLeadId(lead.getId())) {
            throw ApiException.conflict("POD_LEAD_ASSIGNED", "This pod lead already leads a pod");
        }
        pod.setName(name);
        pod.setPodLead(lead);
        return PodDto.from(pod);
    }

    private AppUser requirePodLead(Long userId) {
        AppUser lead = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("Pod lead not found"));
        if (lead.getRole() != Role.POD_LEAD) {
            throw ApiException.badRequest("INVALID_POD_LEAD", "The selected user is not a pod lead");
        }
        if (!lead.isActive()) {
            throw ApiException.badRequest("INACTIVE_POD_LEAD", "The selected pod lead is inactive");
        }
        return lead;
    }

    private Pod find(Long id) {
        return podRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Pod not found"));
    }
}
