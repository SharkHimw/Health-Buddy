package com.heathbuddy.controller;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.common.Result;
import com.heathbuddy.model.UserProfile;
import com.heathbuddy.service.DevelopmentLoginService;
import com.heathbuddy.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

/** 登录注册、登录会话、个人资料以及领养入口。 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserService users;
    private final AuthenticationManager authentications;
    private final SessionAuthenticationStrategy sessions;
    private final HttpSessionSecurityContextRepository contexts;
    private final ObjectProvider<DevelopmentLoginService> developmentLogins;

    public AuthController(UserService users, AuthenticationManager authentications,
                          SessionAuthenticationStrategy sessions, HttpSessionSecurityContextRepository contexts,
                          ObjectProvider<DevelopmentLoginService> developmentLogins) {
        this.users = users;
        this.authentications = authentications;
        this.sessions = sessions;
        this.contexts = contexts;
        this.developmentLogins = developmentLogins;
    }

    public record LoginRequest(String username, String password) {}
    public record RegisterRequest(String username, String password, String nickname) {}
    public record ProfileRequest(String nickname, String avatarUrl, String petName) {}
    public record AdoptRequest(String species, String name) {}
    public record CsrfResponse(String token, String headerName) {}

    @GetMapping("/csrf")
    public Result<CsrfResponse> csrf(CsrfToken token) {
        return Result.ok(new CsrfResponse(token.getToken(), token.getHeaderName()));
    }

    @PostMapping("/register")
    public Result<UserProfile> register(@RequestBody RegisterRequest body,
                                         HttpServletRequest request, HttpServletResponse response) {
        users.register(body.username(), body.password(), body.nickname());
        return Result.ok(signIn(body.username(), body.password(), request, response));
    }

    @PostMapping("/login")
    public Result<UserProfile> login(@RequestBody LoginRequest body,
                                      HttpServletRequest request, HttpServletResponse response) {
        UserService.validatePassword(body.password());
        return Result.ok(signIn(body.username(), body.password(), request, response));
    }

    @PostMapping("/dev-login")
    public Result<UserProfile> developmentLogin(HttpServletRequest request, HttpServletResponse response) {
        var development = developmentLogins.getIfAvailable();
        if (development == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "临时登录入口未开启，请使用账号登录");
        }
        return Result.ok(startSession(development.authenticate(), request, response));
    }

    @GetMapping("/me")
    public Result<UserProfile> me(Authentication authentication) {
        return Result.ok(users.currentProfile(authentication));
    }

    @PutMapping("/me")
    public Result<UserProfile> update(@RequestBody ProfileRequest body, Authentication authentication) {
        return Result.ok(users.updateProfile(authentication, body.nickname(), body.avatarUrl(), body.petName()));
    }

    @PostMapping("/pet")
    public Result<UserProfile> adopt(@RequestBody AdoptRequest body, Authentication authentication) {
        return Result.ok(users.adoptPet(authentication, body.species(), body.name()));
    }

    private UserProfile signIn(String username, String password,
                                HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication;
        try {
            authentication = authentications.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                    UserService.normalizeUsername(username), password));
        } catch (AuthenticationServiceException ex) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "暂时无法访问用户数据库，请稍后重试");
        } catch (AuthenticationException ex) {
            // 不向外泄露账号是否存在或账号状态。
            throw new ApiException(HttpStatus.UNAUTHORIZED, "账号或密码不正确");
        }
        return startSession(authentication, request, response);
    }

    private UserProfile startSession(Authentication authentication,
                                     HttpServletRequest request, HttpServletResponse response) {
        sessions.onAuthentication(authentication, request, response);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return users.currentProfile(authentication);
    }
}
