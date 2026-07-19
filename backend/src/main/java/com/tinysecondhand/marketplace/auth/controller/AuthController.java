package com.tinysecondhand.marketplace.auth.controller;

import com.tinysecondhand.marketplace.auth.dto.AuthDtos;
import com.tinysecondhand.marketplace.auth.service.AuthService;
import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.common.security.ClientIpResolver;
import com.tinysecondhand.marketplace.common.security.RateLimitService;
import com.tinysecondhand.marketplace.common.security.UserPrincipal;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import com.tinysecondhand.marketplace.audit.service.AuditService;
import com.tinysecondhand.marketplace.user.entity.UserRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final UserRepository users;
    private final SecurityContextRepository securityContexts;
    private final RateLimitService rateLimits;
    private final AuditService audit;
    private final ClientIpResolver clientIps;

    public AuthController(
            AuthService authService,
            UserRepository users,
            SecurityContextRepository securityContexts,
            RateLimitService rateLimits,
            AuditService audit,
            ClientIpResolver clientIps) {
        this.authService = authService;
        this.users = users;
        this.securityContexts = securityContexts;
        this.rateLimits = rateLimits;
        this.audit = audit;
        this.clientIps = clientIps;
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthDtos.UserSession signUp(
            @Valid @RequestBody AuthDtos.SignUpRequest request,
            HttpServletRequest servletRequest) {
        rateLimits.check("signup", clientIps.resolve(servletRequest), 5, Duration.ofHours(1));
        return authService.signUp(request);
    }

    @PostMapping("/login")
    public AuthDtos.UserSession login(
            @Valid @RequestBody AuthDtos.LoginRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        rateLimits.check(
                "login",
                clientIps.resolve(servletRequest) + ":" + request.loginIdOrEmail(),
                10,
                Duration.ofMinutes(15));
        UserPrincipal principal = authService.authenticate(request.loginIdOrEmail(), request.password());
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal, null, principal.getAuthorities());
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        servletRequest.getSession(true);
        servletRequest.changeSessionId();
        securityContexts.saveContext(context, servletRequest, servletResponse);
        if (principal.role() == UserRole.ADMIN) {
            users.findById(principal.id()).ifPresent(admin ->
                    audit.record(admin, "ADMIN_LOGIN", "USER", principal.id(),
                            "관리자 콘솔 로그인", null, "SUCCESS"));
        }
        return authService.me(principal.id());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        var session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    @GetMapping("/me")
    public AuthDtos.UserSession me() {
        return authService.me(CurrentUser.require().id());
    }

    @GetMapping("/availability")
    public AuthDtos.AvailabilityResponse availability(
            @RequestParam String field,
            @RequestParam String value,
            HttpServletRequest servletRequest) {
        rateLimits.check("availability", clientIps.resolve(servletRequest), 30, Duration.ofMinutes(5));
        boolean available = switch (field) {
            case "email" -> !users.existsByEmailIgnoreCase(value);
            case "loginId" -> !users.existsByLoginIdIgnoreCase(value);
            case "nickname" -> !users.existsByNicknameIgnoreCase(value);
            default -> false;
        };
        return new AuthDtos.AvailabilityResponse(available);
    }

    @PostMapping("/password/change")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody AuthDtos.PasswordChangeRequest request) {
        authService.changePassword(CurrentUser.require().id(), request);
    }

    @PostMapping("/password/reset/request")
    public AuthDtos.MessageResponse requestReset(
            @Valid @RequestBody AuthDtos.PasswordResetRequest request,
            HttpServletRequest servletRequest) {
        rateLimits.check("password-reset", clientIps.resolve(servletRequest), 5, Duration.ofMinutes(30));
        rateLimits.check("password-reset", request.email(), 3, Duration.ofMinutes(30));
        authService.requestPasswordReset(request.email());
        return new AuthDtos.MessageResponse("계정이 존재하면 재설정 안내를 전송했습니다.");
    }

    @PostMapping("/password/reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmReset(
            @Valid @RequestBody AuthDtos.PasswordResetConfirmRequest request,
            HttpServletRequest servletRequest) {
        rateLimits.check("password-reset", clientIps.resolve(servletRequest), 10, Duration.ofMinutes(30));
        authService.confirmPasswordReset(request.token(), request.newPassword());
    }

    public record CsrfResponse(String headerName, String token) {}
}
