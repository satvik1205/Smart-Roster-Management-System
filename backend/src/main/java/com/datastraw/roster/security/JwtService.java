package com.datastraw.roster.security;

import com.datastraw.roster.domain.AppUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class JwtService {
    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";

    private final SecretKey key;
    private final long accessExpiryMs;
    private final long refreshExpiryMs;
    private final Clock clock;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.access-expiry-ms}") long accessExpiryMs,
                      @Value("${app.jwt.refresh-expiry-ms}") long refreshExpiryMs,
                      Clock clock) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessExpiryMs = accessExpiryMs;
        this.refreshExpiryMs = refreshExpiryMs;
        this.clock = clock;
    }

    public String generateAccessToken(AppUser user) {
        Instant now = clock.instant();
        return generateAccessToken(user, now, now.plusMillis(accessExpiryMs));
    }

    public String generateRefreshToken(AppUser user) {
        Instant now = clock.instant();
        return generateRefreshToken(user, now, now.plusMillis(refreshExpiryMs));
    }

    public String generateAccessToken(AppUser user, Instant issuedAt, Instant expiresAt) {
        return buildToken(user, TYPE_ACCESS, issuedAt, expiresAt);
    }

    public String generateRefreshToken(AppUser user, Instant issuedAt, Instant expiresAt) {
        return buildToken(user, TYPE_REFRESH, issuedAt, expiresAt);
    }

    private String buildToken(AppUser user, String type, Instant issuedAt, Instant expiresAt) {
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(user.getEmail())
                .claim("uid", user.getId())
                .claim("role", user.getRole().name())
                .claim("type", type)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public Instant refreshExpiryFromNow() {
        return clock.instant().plusMillis(refreshExpiryMs);
    }

    public long getAccessExpirySeconds() {
        return accessExpiryMs / 1000L;
    }

    public long getRefreshExpiryMs() {
        return refreshExpiryMs;
    }

    public static String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }
}
