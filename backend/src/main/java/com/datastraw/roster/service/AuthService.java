package com.datastraw.roster.service;

import com.datastraw.roster.domain.AppUser;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.RefreshToken;
import com.datastraw.roster.dto.AuthResponse;
import com.datastraw.roster.dto.LoginRequest;
import com.datastraw.roster.dto.UserDto;
import com.datastraw.roster.repository.AppUserRepository;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.repository.RefreshTokenRepository;
import com.datastraw.roster.security.JwtService;
import com.datastraw.roster.web.ApiException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final AppUserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;

    @Transactional
    public AuthResponse login(LoginRequest request) {
        AppUser user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid email or password");
        }
        if (!user.isActive()) {
            throw ApiException.unauthorized("ACCOUNT_DISABLED", "This account is disabled");
        }
        return issueTokens(user);
    }

    @Transactional
    public AuthResponse refresh(String rawRefreshToken) {
        Claims claims;
        try {
            claims = jwtService.parse(rawRefreshToken);
        } catch (JwtException | IllegalArgumentException ex) {
            throw ApiException.unauthorized("INVALID_REFRESH_TOKEN", "Refresh token is invalid or expired");
        }
        if (!JwtService.TYPE_REFRESH.equals(claims.get("type", String.class))) {
            throw ApiException.unauthorized("INVALID_REFRESH_TOKEN", "Refresh token is invalid or expired");
        }

        String hash = JwtService.hashToken(rawRefreshToken);
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> ApiException.unauthorized("INVALID_REFRESH_TOKEN",
                        "Refresh token is invalid or expired"));

        Instant now = clock.instant();
        if (stored.getRevokedAt() != null || !stored.getExpiresAt().isAfter(now)) {
            throw ApiException.unauthorized("INVALID_REFRESH_TOKEN", "Refresh token is invalid or expired");
        }

        AppUser user = stored.getUser();
        if (!user.isActive()) {
            throw ApiException.unauthorized("ACCOUNT_DISABLED", "This account is disabled");
        }

        stored.setRevokedAt(now);
        refreshTokenRepository.save(stored);
        return issueTokens(user);
    }

    @Transactional(readOnly = true)
    public UserDto me(Long userId) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        Long employeeId = employeeRepository.findByUserId(userId)
                .map(Employee::getId)
                .orElse(null);
        return UserDto.from(user, employeeId);
    }

    @Transactional
    public void logout(Long userId, String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokenRepository.findByTokenHash(JwtService.hashToken(rawRefreshToken))
                    .filter(token -> token.getUser().getId().equals(userId))
                    .ifPresent(token -> {
                        token.setRevokedAt(clock.instant());
                        refreshTokenRepository.save(token);
                    });
            return;
        }

        List<RefreshToken> active = refreshTokenRepository.findAllByUserIdAndRevokedAtIsNull(userId);
        Instant now = clock.instant();
        active.forEach(token -> token.setRevokedAt(now));
        refreshTokenRepository.saveAll(active);
    }

    private AuthResponse issueTokens(AppUser user) {
        Instant now = clock.instant();
        Instant refreshExpiry = now.plusMillis(jwtService.getRefreshExpiryMs());

        String accessToken = jwtService.generateAccessToken(user, now,
                now.plusSeconds(jwtService.getAccessExpirySeconds()));
        String refreshToken = jwtService.generateRefreshToken(user, now, refreshExpiry);

        RefreshToken stored = new RefreshToken(user, JwtService.hashToken(refreshToken), refreshExpiry);
        refreshTokenRepository.save(stored);

        Long employeeId = employeeRepository.findByUserId(user.getId())
                .map(Employee::getId)
                .orElse(null);
        return new AuthResponse(accessToken, refreshToken, "Bearer",
                jwtService.getAccessExpirySeconds(), UserDto.from(user, employeeId));
    }
}
