package com.datastraw.roster.web;

import com.datastraw.roster.dto.AuthResponse;
import com.datastraw.roster.dto.LoginRequest;
import com.datastraw.roster.dto.LogoutRequest;
import com.datastraw.roster.dto.RefreshRequest;
import com.datastraw.roster.dto.UserDto;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @GetMapping("/me")
    public UserDto me(@AuthenticationPrincipal AuthPrincipal current) {
        return authService.me(current.getId());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal AuthPrincipal current,
                                       @RequestBody(required = false) LogoutRequest request) {
        authService.logout(current.getId(), request == null ? null : request.refreshToken());
        return ResponseEntity.noContent().build();
    }
}
