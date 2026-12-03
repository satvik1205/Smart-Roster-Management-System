package com.datastraw.roster.service;

import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.BrandOperatingRule;
import com.datastraw.roster.domain.BrandProcessRule;
import com.datastraw.roster.domain.CalendarType;
import com.datastraw.roster.domain.ProcessEntity;
import com.datastraw.roster.dto.BrandOperatingRuleDto;
import com.datastraw.roster.dto.BrandOperatingRuleRequest;
import com.datastraw.roster.dto.BrandProcessRuleDto;
import com.datastraw.roster.dto.BrandProcessRuleRequest;
import com.datastraw.roster.repository.BrandOperatingRuleRepository;
import com.datastraw.roster.repository.BrandRepository;
import com.datastraw.roster.repository.ProcessRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BrandOperatingRuleService {
    private final BrandOperatingRuleRepository ruleRepository;
    private final BrandRepository brandRepository;
    private final ProcessRepository processRepository;
    private final AccessGuard accessGuard;

    @Transactional(readOnly = true)
    public BrandOperatingRuleDto get(Long brandId, AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        Brand brand = findBrand(brandId);
        BrandOperatingRule rule = ruleRepository.findDetailedByBrandId(brandId).orElse(null);
        return toDto(brand, rule);
    }

    @Transactional
    public BrandOperatingRuleDto update(Long brandId, BrandOperatingRuleRequest request,
                                        AuthPrincipal current) {
        accessGuard.requireBrandWrite(current);
        Brand brand = findBrand(brandId);
        List<ProcessEntity> processes = processRepository.findAll(Sort.by(Sort.Direction.ASC, "name"));
        Map<Long, Integer> requested = validateRules(request.processRules(), processes);

        BrandOperatingRule rule = ruleRepository.findDetailedByBrandId(brandId)
                .orElseGet(() -> new BrandOperatingRule(brand, request.calendarType()));
        rule.setCalendarType(request.calendarType());

        Map<Long, BrandProcessRule> existing = rule.getProcessRules().stream()
                .collect(Collectors.toMap(
                        processRule -> processRule.getProcess().getId(),
                        Function.identity(),
                        (first, second) -> first,
                        LinkedHashMap::new));

        for (ProcessEntity process : processes) {
            int minHeadcount = requested.get(process.getId());
            BrandProcessRule processRule = existing.remove(process.getId());
            if (processRule == null) {
                rule.getProcessRules().add(new BrandProcessRule(process, minHeadcount));
            } else {
                processRule.setMinHeadcount(minHeadcount);
            }
        }
        rule.getProcessRules().removeAll(existing.values());

        BrandOperatingRule saved = ruleRepository.save(rule);
        return toDto(brand, saved);
    }

    private Map<Long, Integer> validateRules(List<BrandProcessRuleRequest> requestedRules,
                                             List<ProcessEntity> processes) {
        Map<Long, Integer> requested = new LinkedHashMap<>();
        for (BrandProcessRuleRequest request : requestedRules) {
            if (requested.put(request.processId(), request.minHeadcount()) != null) {
                throw ApiException.badRequest("INVALID_OPERATING_RULES",
                        "Each process can appear only once in the operating rules");
            }
        }
        Map<Long, ProcessEntity> knownProcesses = processes.stream()
                .collect(Collectors.toMap(ProcessEntity::getId, Function.identity()));
        if (!knownProcesses.keySet().equals(requested.keySet())) {
            throw ApiException.badRequest("INVALID_OPERATING_RULES",
                    "Operating rules must include every known process exactly once");
        }
        return requested;
    }

    private BrandOperatingRuleDto toDto(Brand brand, BrandOperatingRule rule) {
        CalendarType calendarType = rule == null ? CalendarType.DAYS_365 : rule.getCalendarType();
        Map<Long, Integer> configured = rule == null
                ? Map.of()
                : rule.getProcessRules().stream().collect(Collectors.toMap(
                        processRule -> processRule.getProcess().getId(),
                        BrandProcessRule::getMinHeadcount,
                        (first, second) -> first));
        List<BrandProcessRuleDto> processRules = processRepository
                .findAll(Sort.by(Sort.Direction.ASC, "name")).stream()
                .map(process -> new BrandProcessRuleDto(
                        process.getId(),
                        process.getName().name(),
                        configured.getOrDefault(process.getId(), 0)))
                .toList();
        return new BrandOperatingRuleDto(brand.getId(), calendarType, processRules);
    }

    private Brand findBrand(Long brandId) {
        return brandRepository.findById(brandId)
                .orElseThrow(() -> ApiException.notFound("Brand not found"));
    }
}
