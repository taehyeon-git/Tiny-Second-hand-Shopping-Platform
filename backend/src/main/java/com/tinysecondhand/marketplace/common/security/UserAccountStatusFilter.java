package com.tinysecondhand.marketplace.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tinysecondhand.marketplace.common.error.ApiErrorResponse;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class UserAccountStatusFilter extends OncePerRequestFilter {
    private final AccountSecurityService accounts;
    private final ObjectMapper objectMapper;

    public UserAccountStatusFilter(AccountSecurityService accounts, ObjectMapper objectMapper) {
        this.accounts = accounts;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            try {
                accounts.requireCurrent(principal);
            } catch (BusinessException exception) {
                SecurityContextHolder.clearContext();
                var session = request.getSession(false);
                if (session != null) {
                    try {
                        session.invalidate();
                    } catch (IllegalStateException ignored) {
                        // The session was already invalidated by the account security event.
                    }
                }
                writeError(response, request, exception.getErrorCode(), exception.getMessage());
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private void writeError(
            HttpServletResponse response,
            HttpServletRequest request,
            ErrorCode code,
            String message) throws IOException {
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), new ApiErrorResponse(
                Instant.now(),
                code.status().value(),
                code.name(),
                message,
                List.of(),
                (String) request.getAttribute("requestId")));
    }
}
