package com.heathbuddy.model;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public final class AccountPrincipal implements UserDetails, CredentialsContainer {
    private final String id;
    private final String username;
    private String passwordHash;
    private final boolean enabled;

    public AccountPrincipal(UserAccount account) {
        id = account.id();
        username = account.username();
        passwordHash = account.passwordHash();
        enabled = "ACTIVE".equals(account.status());
    }

    public String id() { return id; }
    @Override public String getUsername() { return username; }
    @Override public String getPassword() { return passwordHash; }
    @Override public void eraseCredentials() { passwordHash = null; }
    @Override public boolean isEnabled() { return enabled; }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }
}
