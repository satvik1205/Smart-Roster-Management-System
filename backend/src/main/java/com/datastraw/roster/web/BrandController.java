package com.datastraw.roster.web;

import com.datastraw.roster.dto.BrandDto;
import com.datastraw.roster.dto.BrandRequest;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.BrandService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/brands")
@RequiredArgsConstructor
public class BrandController {
    private final BrandService brandService;

    @GetMapping
    public List<BrandDto> list(@AuthenticationPrincipal AuthPrincipal current) {
        return brandService.list(current);
    }

    @GetMapping("/{id}")
    public BrandDto get(@PathVariable Long id, @AuthenticationPrincipal AuthPrincipal current) {
        return brandService.get(id, current);
    }

    @PostMapping
    public ResponseEntity<BrandDto> create(@Valid @RequestBody BrandRequest request,
                                           @AuthenticationPrincipal AuthPrincipal current) {
        return ResponseEntity.status(HttpStatus.CREATED).body(brandService.create(request, current));
    }

    @PutMapping("/{id}")
    public BrandDto update(@PathVariable Long id, @Valid @RequestBody BrandRequest request,
                           @AuthenticationPrincipal AuthPrincipal current) {
        return brandService.update(id, request, current);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @AuthenticationPrincipal AuthPrincipal current) {
        brandService.delete(id, current);
        return ResponseEntity.noContent().build();
    }
}
