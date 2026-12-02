package com.datastraw.roster.security;

import com.datastraw.roster.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {
    private final AppUserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository.findByEmailIgnoreCase(username)
                .map(AuthPrincipal::from)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }

    public AuthPrincipal loadById(Long id) {
        return userRepository.findById(id)
                .map(AuthPrincipal::from)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }
}
