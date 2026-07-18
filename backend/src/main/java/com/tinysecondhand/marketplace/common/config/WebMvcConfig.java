package com.tinysecondhand.marketplace.common.config;

import com.tinysecondhand.marketplace.common.security.SessionIdentityInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {
    private final SessionIdentityInterceptor sessionIdentity;

    public WebMvcConfig(SessionIdentityInterceptor sessionIdentity) {
        this.sessionIdentity = sessionIdentity;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(sessionIdentity).addPathPatterns("/api/**");
    }
}
