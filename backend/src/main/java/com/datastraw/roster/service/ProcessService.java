package com.datastraw.roster.service;

import com.datastraw.roster.domain.ProcessEntity;
import com.datastraw.roster.dto.ProcessDto;
import com.datastraw.roster.dto.ProcessRequest;
import com.datastraw.roster.repository.ProcessRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProcessService {
    private final ProcessRepository processRepository;
    private final AccessGuard accessGuard;

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "processes", key = "'all'")
    public List<ProcessDto> list(AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        return processRepository.findAll(Sort.by(Sort.Direction.ASC, "name"))
                .stream()
                .map(ProcessDto::from)
                .toList();
    }

    @Transactional
    @CacheEvict(cacheNames = "processes", allEntries = true)
    public ProcessDto create(ProcessRequest request, AuthPrincipal current) {
        accessGuard.requireProcessWrite(current);
        if (processRepository.existsByName(request.name())) {
            throw ApiException.conflict("PROCESS_EXISTS", "This process already exists");
        }
        ProcessEntity process = processRepository.save(new ProcessEntity(request.name()));
        return ProcessDto.from(process);
    }
}
