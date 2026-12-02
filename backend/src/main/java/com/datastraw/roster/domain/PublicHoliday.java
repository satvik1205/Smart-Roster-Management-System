package com.datastraw.roster.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "public_holidays")
@Getter
@Setter
@NoArgsConstructor
public class PublicHoliday {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "holiday_date", nullable = false, unique = true)
    private LocalDate date;

    public PublicHoliday(String name, LocalDate date) {
        this.name = name;
        this.date = date;
    }
}
