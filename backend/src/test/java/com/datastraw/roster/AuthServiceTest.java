package com.datastraw.roster;

import com.datastraw.roster.domain.AppUser;
import com.datastraw.roster.domain.RefreshToken;
import com.datastraw.roster.domain.Role;
import com.datastraw.roster.dto.AuthResponse;
import com.datastraw.roster.dto.LoginRequest;
import com.datastraw.roster.repository.AppUserRepository;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.repository.RefreshTokenRepository;
import com.datastraw.roster.security.JwtService;
import com.datastraw.roster.service.AuthService;
import com.datastraw.roster.web.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    private static final String SECRET = "unit-test-secret-that-is-long-enough-for-hs256-0123456789";
    private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");

    @Mock
    private AppUserRepository userRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    private JwtService jwtService;
    private AuthService authService;
    private AppUser user;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        jwtService = new JwtService(SECRET, 900_000L, 1_209_600_000L, clock);
        authService = new AuthService(userRepository, employeeRepository, refreshTokenRepository,
                passwordEncoder, jwtService, clock);

        user = new AppUser("admin@datastraw.test", "hash", Role.ADMIN, true);
        user.setId(1L);

        lenient().when(employeeRepository.findByUserId(1L)).thenReturn(Optional.empty());
        lenient().when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void loginSucceedsWithValidCredentials() {
        when(userRepository.findByEmailIgnoreCase("admin@datastraw.test"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Admin@123", "hash")).thenReturn(true);

        AuthResponse response = authService.login(new LoginRequest("admin@datastraw.test", "Admin@123"));

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.user().email()).isEqualTo("admin@datastraw.test");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void loginRejectsWrongPassword() {
        when(userRepository.findByEmailIgnoreCase("admin@datastraw.test"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("admin@datastraw.test", "wrong")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiException = (ApiException) ex;
                    assertThat(apiException.getStatus().value()).isEqualTo(401);
                    assertThat(apiException.getCode()).isEqualTo("INVALID_CREDENTIALS");
                });
    }

    @Test
    void loginRejectsDisabledAccount() {
        user.setActive(false);
        when(userRepository.findByEmailIgnoreCase("admin@datastraw.test"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Admin@123", "hash")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("admin@datastraw.test", "Admin@123")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("ACCOUNT_DISABLED"));
    }

    @Test
    void refreshSucceedsAndRevokesOldToken() {
        String token = jwtService.generateRefreshToken(user, NOW, NOW.plusSeconds(3600));
        RefreshToken stored = new RefreshToken(user, JwtService.hashToken(token), NOW.plusSeconds(3600));
        when(refreshTokenRepository.findByTokenHash(JwtService.hashToken(token)))
                .thenReturn(Optional.of(stored));

        AuthResponse response = authService.refresh(token);

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(stored.getRevokedAt()).isEqualTo(NOW);
        verify(refreshTokenRepository, times(2)).save(any(RefreshToken.class));
    }

    @Test
    void refreshRejectsExpiredToken() {
        String token = jwtService.generateRefreshToken(user, NOW.minusSeconds(7200), NOW.minusSeconds(60));

        assertThatThrownBy(() -> authService.refresh(token))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("INVALID_REFRESH_TOKEN"));
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void refreshRejectsRevokedToken() {
        String token = jwtService.generateRefreshToken(user, NOW, NOW.plusSeconds(3600));
        RefreshToken stored = new RefreshToken(user, JwtService.hashToken(token), NOW.plusSeconds(3600));
        stored.setRevokedAt(NOW.minusSeconds(30));
        when(refreshTokenRepository.findByTokenHash(JwtService.hashToken(token)))
                .thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> authService.refresh(token))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("INVALID_REFRESH_TOKEN"));
    }
}
