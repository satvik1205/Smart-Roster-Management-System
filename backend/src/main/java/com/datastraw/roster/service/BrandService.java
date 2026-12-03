package com.datastraw.roster.service;

import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.dto.BrandDto;
import com.datastraw.roster.dto.BrandRequest;
import com.datastraw.roster.repository.BrandRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BrandService {
    private final BrandRepository brandRepository;
    private final AccessGuard accessGuard;

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "brands", key = "'all'")
    public List<BrandDto> list(AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        return brandRepository.findAllByOrderByNameAsc().stream().map(BrandDto::from).toList();
    }

    @Transactional(readOnly = true)
    public BrandDto get(Long id, AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        return BrandDto.from(find(id));
    }

    @Transactional
    @CacheEvict(cacheNames = "brands", allEntries = true)
    public BrandDto create(BrandRequest request, AuthPrincipal current) {
        accessGuard.requireBrandWrite(current);
        String name = request.name().trim();
        if (brandRepository.existsByNameIgnoreCase(name)) {
            throw ApiException.conflict("BRAND_EXISTS", "A brand with this name already exists");
        }
        boolean active = request.active() == null || request.active();
        Brand brand = brandRepository.save(new Brand(name, active));
        return BrandDto.from(brand);
    }

    @Transactional
    @CacheEvict(cacheNames = "brands", allEntries = true)
    public BrandDto update(Long id, BrandRequest request, AuthPrincipal current) {
        accessGuard.requireBrandWrite(current);
        Brand brand = find(id);
        String name = request.name().trim();
        brandRepository.findByNameIgnoreCase(name)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw ApiException.conflict("BRAND_EXISTS", "A brand with this name already exists");
                });
        brand.setName(name);
        if (request.active() != null) {
            brand.setActive(request.active());
        }
        return BrandDto.from(brand);
    }

    @Transactional
    @CacheEvict(cacheNames = "brands", allEntries = true)
    public void delete(Long id, AuthPrincipal current) {
        accessGuard.requireBrandWrite(current);
        brandRepository.delete(find(id));
    }

    private Brand find(Long id) {
        return brandRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Brand not found"));
    }
}
