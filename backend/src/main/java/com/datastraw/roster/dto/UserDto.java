package com.datastraw.roster.dto;

import com.datastraw.roster.domain.AppUser;
import com.datastraw.roster.domain.Role;

public record UserDto(
        Long id,
        String email,
        Role role,
        boolean active,
        Long employeeId
) {
    public static UserDto from(AppUser user, Long employeeId) {
        return new UserDto(user.getId(), user.getEmail(), user.getRole(), user.isActive(), employeeId);
    }
}
