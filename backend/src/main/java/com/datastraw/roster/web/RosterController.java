package com.datastraw.roster.web;

import com.datastraw.roster.dto.PublishResultDto;
import com.datastraw.roster.dto.RosterBrandViewDto;
import com.datastraw.roster.dto.RosterChangeSimulationDto;
import com.datastraw.roster.dto.RosterConflictDto;
import com.datastraw.roster.dto.RosterEditResultDto;
import com.datastraw.roster.dto.RosterEntryUpdateRequest;
import com.datastraw.roster.dto.RosterFixRequest;
import com.datastraw.roster.dto.RosterMonthDto;
import com.datastraw.roster.dto.RosterPeriodRequest;
import com.datastraw.roster.dto.RosterPodViewDto;
import com.datastraw.roster.dto.RosterProcessViewDto;
import com.datastraw.roster.dto.RosterPublishRequest;
import com.datastraw.roster.dto.RosterSimulateChangeRequest;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.RosterEditService;
import com.datastraw.roster.service.RosterGenerationService;
import com.datastraw.roster.service.RosterOperationsService;
import com.datastraw.roster.service.RosterPublishService;
import com.datastraw.roster.service.RosterQueryService;
import com.datastraw.roster.service.SimulateChangeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/rosters")
@RequiredArgsConstructor
public class RosterController {
    private final RosterGenerationService generationService;
    private final RosterQueryService queryService;
    private final RosterOperationsService operationsService;
    private final RosterPublishService publishService;
    private final RosterEditService editService;
    private final SimulateChangeService simulateChangeService;

    @PostMapping("/generate")
    public RosterMonthDto generate(@Valid @RequestBody RosterPeriodRequest request,
                                   @AuthenticationPrincipal AuthPrincipal current) {
        return generationService.generate(request, current);
    }

    @GetMapping("/{year}/{month}")
    public RosterMonthDto month(@PathVariable int year, @PathVariable int month,
                                @AuthenticationPrincipal AuthPrincipal current) {
        return queryService.month(year, month, current);
    }

    @GetMapping("/{year}/{month}/conflicts")
    public List<RosterConflictDto> conflicts(@PathVariable int year, @PathVariable int month,
                                             @AuthenticationPrincipal AuthPrincipal current) {
        return queryService.conflicts(year, month, current);
    }

    @GetMapping("/{year}/{month}/pods/{podId}")
    public RosterPodViewDto podView(@PathVariable int year, @PathVariable int month,
                                    @PathVariable Long podId,
                                    @AuthenticationPrincipal AuthPrincipal current) {
        return queryService.podView(year, month, podId, current);
    }

    @GetMapping("/{year}/{month}/brands/{brandId}")
    public RosterBrandViewDto brandView(@PathVariable int year, @PathVariable int month,
                                        @PathVariable Long brandId,
                                        @AuthenticationPrincipal AuthPrincipal current) {
        return queryService.brandView(year, month, brandId, current);
    }

    @GetMapping("/{year}/{month}/processes/{processId}")
    public RosterProcessViewDto processView(@PathVariable int year, @PathVariable int month,
                                            @PathVariable Long processId,
                                            @AuthenticationPrincipal AuthPrincipal current) {
        return queryService.processView(year, month, processId, current);
    }

    @PostMapping("/{year}/{month}/revalidate")
    public List<RosterConflictDto> revalidate(@PathVariable int year, @PathVariable int month,
                                              @AuthenticationPrincipal AuthPrincipal current) {
        return operationsService.revalidate(year, month, current);
    }

    @PostMapping("/{year}/{month}/publish")
    public PublishResultDto publish(@PathVariable int year, @PathVariable int month,
                                    @Valid @RequestBody RosterPublishRequest request,
                                    @AuthenticationPrincipal AuthPrincipal current) {
        return publishService.publish(year, month, request, current);
    }

    @PostMapping("/{year}/{month}/conflicts/{conflictId}/fix")
    public RosterMonthDto fixConflict(@PathVariable int year, @PathVariable int month,
                                      @PathVariable Long conflictId,
                                      @Valid @RequestBody RosterFixRequest request,
                                      @AuthenticationPrincipal AuthPrincipal current) {
        return operationsService.fixConflict(year, month, conflictId, request, current);
    }

    @PatchMapping("/entries/{entryId}")
    public RosterEditResultDto updateEntry(@PathVariable Long entryId,
                                           @Valid @RequestBody RosterEntryUpdateRequest request,
                                           @AuthenticationPrincipal AuthPrincipal current) {
        return editService.updateEntry(entryId, request, current);
    }

    @PostMapping("/{year}/{month}/simulate-change")
    public RosterChangeSimulationDto simulateChange(
            @PathVariable int year, @PathVariable int month,
            @Valid @RequestBody RosterSimulateChangeRequest request,
            @AuthenticationPrincipal AuthPrincipal current) {
        return simulateChangeService.simulate(year, month, request, current);
    }
}
