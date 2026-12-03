package com.datastraw.roster.repository;

import com.datastraw.roster.domain.BrandOperatingRule;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BrandOperatingRuleRepository extends JpaRepository<BrandOperatingRule, Long> {
    Optional<BrandOperatingRule> findByBrandId(Long brandId);

    @EntityGraph(attributePaths = {"brand", "processRules", "processRules.process"})
    @Query("""
            select distinct rule
            from BrandOperatingRule rule
            where rule.brand.id = :brandId
            """)
    Optional<BrandOperatingRule> findDetailedByBrandId(@Param("brandId") Long brandId);

    @Query("""
            select distinct rule
            from BrandOperatingRule rule
            left join fetch rule.brand
            left join fetch rule.processRules processRule
            left join fetch processRule.process
            """)
    List<BrandOperatingRule> findAllWithDetails();
}
