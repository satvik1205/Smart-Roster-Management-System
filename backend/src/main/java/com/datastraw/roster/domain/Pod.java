package com.datastraw.roster.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "pods")
@Getter
@Setter
@NoArgsConstructor
public class Pod {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pod_lead_id", nullable = false, foreignKey = @ForeignKey(name = "fk_pod_lead"))
    private AppUser podLead;

    public Pod(String name, AppUser podLead) {
        this.name = name;
        this.podLead = podLead;
    }
}
