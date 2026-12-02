package com.datastraw.roster.web;

import com.datastraw.roster.dto.PublicHolidayDto;
import com.datastraw.roster.dto.PublicHolidayRequest;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.PublicHolidayService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/public-holidays")
@RequiredArgsConstructor
public class PublicHolidayController {
    private final PublicHolidayService holidayService;

    @GetMapping
    public List<PublicHolidayDto> list(@AuthenticationPrincipal AuthPrincipal current) {
        return holidayService.list(current);
    }

    @GetMapping("/{id}")
    public PublicHolidayDto get(@PathVariable Long id,
                                @AuthenticationPrincipal AuthPrincipal current) {
        return holidayService.get(id, current);
    }

    @PostMapping
    public ResponseEntity<PublicHolidayDto> create(
            @Valid @RequestBody PublicHolidayRequest request,
            @AuthenticationPrincipal AuthPrincipal current) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(holidayService.create(request, current));
    }

    @PutMapping("/{id}")
    public PublicHolidayDto update(@PathVariable Long id,
                                   @Valid @RequestBody PublicHolidayRequest request,
                                   @AuthenticationPrincipal AuthPrincipal current) {
        return holidayService.update(id, request, current);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @AuthenticationPrincipal AuthPrincipal current) {
        holidayService.delete(id, current);
        return ResponseEntity.noContent().build();
    }
}
