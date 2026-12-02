package com.datastraw.roster.web;

import com.datastraw.roster.dto.PodDto;
import com.datastraw.roster.dto.PodRequest;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.PodService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/pods")
@RequiredArgsConstructor
public class PodController {
    private final PodService podService;

    @GetMapping
    public List<PodDto> list(@AuthenticationPrincipal AuthPrincipal current) {
        return podService.list(current);
    }

    @GetMapping("/{id}")
    public PodDto get(@PathVariable Long id, @AuthenticationPrincipal AuthPrincipal current) {
        return podService.get(id, current);
    }

    @PostMapping
    public ResponseEntity<PodDto> create(@Valid @RequestBody PodRequest request,
                                         @AuthenticationPrincipal AuthPrincipal current) {
        return ResponseEntity.status(HttpStatus.CREATED).body(podService.create(request, current));
    }

    @PutMapping("/{id}")
    public PodDto update(@PathVariable Long id, @Valid @RequestBody PodRequest request,
                         @AuthenticationPrincipal AuthPrincipal current) {
        return podService.update(id, request, current);
    }
}
