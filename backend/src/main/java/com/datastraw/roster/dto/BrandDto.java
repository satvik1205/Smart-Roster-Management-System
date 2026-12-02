package com.datastraw.roster.dto;

import com.datastraw.roster.domain.Brand;

public record BrandDto(Long id, String name, boolean active) {
    public static BrandDto from(Brand brand) {
        return new BrandDto(brand.getId(), brand.getName(), brand.isActive());
    }
}
