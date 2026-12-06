package com.example.webdev2.security;

import com.example.webdev2.model.ClinicUser;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Spring Security {@link UserDetails} wrapper around {@link ClinicUser} carrying
 * the user's normalized role authority and optional linked {@code ownerId} for
 * object-ownership authorization checks.
 */
public class ClinicUserPrincipal implements UserDetails {

    private final Long id;
    private final String username;
    private final String passwordHash;
    private final String displayName;
    private final String role;
    private final Long ownerId;
    private final boolean enabled;
    private final List<GrantedAuthority> authorities;

    public ClinicUserPrincipal(ClinicUser user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.passwordHash = user.getPasswordHash();
        this.displayName = user.getDisplayName();
        this.role = normalizeRole(user.getRole());
        this.ownerId = user.getOwnerId();
        this.enabled = user.isEnabled();
        this.authorities = List.of(new SimpleGrantedAuthority(this.role));
    }

    private static String normalizeRole(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            return "ROLE_READER";
        }
        String upper = rawRole.trim().toUpperCase();
        return upper.startsWith("ROLE_") ? upper : "ROLE_" + upper;
    }

    public Long getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getRole() {
        return role;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
