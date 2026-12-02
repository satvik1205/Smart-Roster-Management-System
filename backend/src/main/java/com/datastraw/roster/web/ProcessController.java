package com.datastraw.roster.web;

import com.datastraw.roster.dto.ProcessDto;
import com.datastraw.roster.dto.ProcessRequest;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.ProcessService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/processes")
@RequiredArgsConstructor
public class ProcessController {
    private final ProcessService processService;

    @GetMapping
    public List<ProcessDto> list(@AuthenticationPrincipal AuthPrincipal current) {
        return processService.list(current);
    }

    @PostMapping
    public ResponseEntity<ProcessDto> create(@Valid @RequestBody ProcessRequest request,
                                             @AuthenticationPrincipal AuthPrincipal current) {
        return ResponseEntity.status(HttpStatus.CREATED).body(processService.create(request, current));
    }
}
