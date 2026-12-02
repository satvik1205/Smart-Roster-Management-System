package com.datastraw.roster.web;

import com.datastraw.roster.dto.BrandOperatingRuleDto;
import com.datastraw.roster.dto.BrandOperatingRuleRequest;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.BrandOperatingRuleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/brands/{brandId}/operating-rules")
@RequiredArgsConstructor
public class BrandOperatingRuleController {
    private final BrandOperatingRuleService operatingRuleService;

    @GetMapping
    public BrandOperatingRuleDto get(@PathVariable Long brandId,
                                     @AuthenticationPrincipal AuthPrincipal current) {
        return operatingRuleService.get(brandId, current);
    }

    @PutMapping
    public BrandOperatingRuleDto update(@PathVariable Long brandId,
                                        @Valid @RequestBody BrandOperatingRuleRequest request,
                                        @AuthenticationPrincipal AuthPrincipal current) {
        return operatingRuleService.update(brandId, request, current);
    }
}
