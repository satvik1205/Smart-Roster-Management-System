package com.datastraw.roster.dto;

import com.datastraw.roster.domain.ProcessEntity;

public record ProcessDto(Long id, String name) {
    public static ProcessDto from(ProcessEntity process) {
        return new ProcessDto(process.getId(), process.getName().name());
    }
}
