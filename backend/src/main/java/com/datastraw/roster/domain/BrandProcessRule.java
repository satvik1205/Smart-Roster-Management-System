package com.datastraw.roster.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "brand_process_rules", uniqueConstraints = @UniqueConstraint(
        name = "uk_brand_process_rule",
        columnNames = {"operating_rule_id", "process_id"}))
@Getter
@Setter
@NoArgsConstructor
public class BrandProcessRule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operating_rule_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_process_rule_operating_rule"))
    private BrandOperatingRule operatingRule;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "process_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_process_rule_process"))
    private ProcessEntity process;

    @Column(name = "min_headcount", nullable = false)
    private int minHeadcount;

    public BrandProcessRule(ProcessEntity process, int minHeadcount) {
        this.process = process;
        this.minHeadcount = minHeadcount;
    }
}
