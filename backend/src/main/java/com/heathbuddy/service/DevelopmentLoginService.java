package com.heathbuddy.service;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.model.AccountPrincipal;
import com.heathbuddy.repository.PetRepository;
import com.heathbuddy.repository.UserRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@ConditionalOnProperty(name = "app.dev-login-enabled", havingValue = "true")
public class DevelopmentLoginService {
    // 冒号不在正常注册或旧用户名的允许范围内，避免体验入口进入真实用户账号。
    private static final String USERNAME = "dev:quick-entry";
    private final UserRepository users;
    private final PetRepository pets;
    private final PasswordEncoder passwords;

    public DevelopmentLoginService(UserRepository users, PetRepository pets, PasswordEncoder passwords) {
        this.users = users;
        this.pets = pets;
        this.passwords = passwords;
    }

    @Transactional
    public Authentication authenticate() {
        var account = users.developmentAccount(USERNAME, passwords.encode(UUID.randomUUID().toString()));
        if (!"ACTIVE".equals(account.status())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "体验账号已停用，请使用普通账号登录");
        }
        if (pets.current(account.id()).isEmpty() && !pets.adopt(account.id(), "GOOSE", "团团")) {
            throw new ApiException(HttpStatus.CONFLICT, "体验伙伴尚未准备好，请先完成数据库升级");
        }
        var principal = new AccountPrincipal(account);
        principal.eraseCredentials();
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    }
}
