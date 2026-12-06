package com.example.webdev2.security;

import com.example.webdev2.model.ClinicUser;
import com.example.webdev2.repository.ClinicUserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads application accounts from the {@code clinic_user} MySQL table for
 * Spring Security session authentication.
 */
@Service
public class ClinicUserDetailsService implements UserDetailsService {

    private final ClinicUserRepository clinicUserRepository;

    public ClinicUserDetailsService(ClinicUserRepository clinicUserRepository) {
        this.clinicUserRepository = clinicUserRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        if (username == null || username.isBlank()) {
            throw new UsernameNotFoundException("Username is required.");
        }
        ClinicUser user = clinicUserRepository.findByUsernameIgnoreCase(username.trim())
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
        return new ClinicUserPrincipal(user);
    }
}
