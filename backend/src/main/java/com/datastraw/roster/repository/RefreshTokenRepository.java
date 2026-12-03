package com.datastraw.roster.repository;

import com.datastraw.roster.domain.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    Optional<RefreshToken> findByTokenHashAndUserId(String tokenHash, Long userId);

    List<RefreshToken> findAllByUserIdAndRevokedAtIsNull(Long userId);
}
