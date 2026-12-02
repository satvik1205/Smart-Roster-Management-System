package com.datastraw.roster.repository;

import com.datastraw.roster.domain.BrandOperatingRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BrandOperatingRuleRepository extends JpaRepository<BrandOperatingRule, Long> {
    Optional<BrandOperatingRule> findByBrandId(Long brandId);
}
