package com.texity.udgirfashion.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AdminCheckInterceptor adminCheck;

    public WebConfig(AdminCheckInterceptor adminCheck) {
        this.adminCheck = adminCheck;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminCheck)
                .addPathPatterns("/api/admin/**")
                // TEMPORARY: user creation is open to everyone until security is added. Remove this line then.
                .excludePathPatterns("/api/admin/users", "/api/admin/users/**");
    }
}
