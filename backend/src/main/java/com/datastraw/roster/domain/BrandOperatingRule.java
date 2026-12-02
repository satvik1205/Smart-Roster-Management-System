package com.datastraw.roster.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "brand_operating_rules", uniqueConstraints = @UniqueConstraint(
        name = "uk_brand_operating_rule_brand",
        columnNames = {"brand_id"}))
@Getter
@Setter
@NoArgsConstructor
public class BrandOperatingRule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "brand_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_operating_rule_brand"))
    private Brand brand;

    @Enumerated(EnumType.STRING)
    @Column(name = "calendar_type", nullable = false, length = 30)
    private CalendarType calendarType = CalendarType.DAYS_365;

    @OneToMany(mappedBy = "operatingRule", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BrandProcessRule> processRules = new ArrayList<>();

    public BrandOperatingRule(Brand brand, CalendarType calendarType) {
        this.brand = brand;
        this.calendarType = calendarType;
    }

    public void replaceProcessRules(List<BrandProcessRule> rules) {
        processRules.clear();
        rules.forEach(rule -> {
            rule.setOperatingRule(this);
            processRules.add(rule);
        });
    }
}
