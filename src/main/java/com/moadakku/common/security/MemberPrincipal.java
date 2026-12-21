package com.moadakku.common.security;

import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public final class MemberPrincipal
        implements UserDetails, CredentialsContainer {

    private final Integer userId;
    private final String username;
    private String password;
    private final String role;
    private final boolean enabled;

    public MemberPrincipal(User user) {
        this.userId = user.getId();
        this.username = user.getLoginId() != null
            ? user.getLoginId()
            : "kakao:" + user.getId();

        this.password = user.getPasswordHash();
        this.role = user.getRole().name();
        this.enabled = user.getStatus() == UserStatus.ACTIVE;
    }

    public Integer getUserId() {
        return userId;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(
            new SimpleGrantedAuthority("ROLE_" + role)
        );
    }

    @Override
    public boolean isEnabled() {
        return enabled;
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
    public void eraseCredentials() {
        this.password = null;
    }
}