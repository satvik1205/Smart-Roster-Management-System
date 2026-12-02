package com.datastraw.roster.dto;

import com.datastraw.roster.domain.Pod;

public record PodDto(
        Long id,
        String name,
        Long podLeadId,
        String podLeadEmail
) {
    public static PodDto from(Pod pod) {
        return new PodDto(
                pod.getId(),
                pod.getName(),
                pod.getPodLead().getId(),
                pod.getPodLead().getEmail());
    }
}
