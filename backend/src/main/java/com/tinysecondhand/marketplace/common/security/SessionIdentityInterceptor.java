package com.tinysecondhand.marketplace.common.security;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class SessionIdentityInterceptor implements HandlerInterceptor {
    public static final String EXPECTED_USER_HEADER = "X-Expected-User-Id";
    public static final String AUTHENTICATED_USER_HEADER = "X-Authenticated-User-Id";

    private static final Set<String> SESSION_TRANSITION_ENDPOINTS = Set.of(
            "/api/auth/login",
            "/api/auth/signup",
            "/api/auth/password/reset/request",
            "/api/auth/password/reset/confirm");

    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler) {
        Long actualUserId = CurrentUser.idOrNull();
        if (actualUserId == null) {
            return true;
        }

        response.setHeader(AUTHENTICATED_USER_HEADER, actualUserId.toString());
        String expectedUserId = request.getHeader(EXPECTED_USER_HEADER);
        if (expectedUserId == null
                || isReadOnly(request.getMethod())
                || SESSION_TRANSITION_ENDPOINTS.contains(request.getRequestURI())) {
            return true;
        }

        try {
            if (!actualUserId.equals(Long.valueOf(expectedUserId))) {
                throw new BusinessException(ErrorCode.SESSION_USER_MISMATCH);
            }
        } catch (NumberFormatException exception) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "세션 사용자 정보가 올바르지 않습니다.");
        }
        return true;
    }

    private boolean isReadOnly(String method) {
        return HttpMethod.GET.matches(method)
                || HttpMethod.HEAD.matches(method)
                || HttpMethod.OPTIONS.matches(method);
    }
}
