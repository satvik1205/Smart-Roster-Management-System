package com.datastraw.roster.web;

import com.datastraw.roster.dto.AssignmentDto;
import com.datastraw.roster.dto.AssignmentRequest;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.AssignmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/assignments")
@RequiredArgsConstructor
public class AssignmentController {
    private final AssignmentService assignmentService;

    @GetMapping
    public List<AssignmentDto> list(@AuthenticationPrincipal AuthPrincipal current) {
        return assignmentService.list(current);
    }

    @GetMapping("/{id}")
    public AssignmentDto get(@PathVariable Long id, @AuthenticationPrincipal AuthPrincipal current) {
        return assignmentService.get(id, current);
    }

    @PostMapping
    public ResponseEntity<AssignmentDto> create(@Valid @RequestBody AssignmentRequest request,
                                                @AuthenticationPrincipal AuthPrincipal current) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assignmentService.create(request, current));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @AuthenticationPrincipal AuthPrincipal current) {
        assignmentService.delete(id, current);
        return ResponseEntity.noContent().build();
    }
}
