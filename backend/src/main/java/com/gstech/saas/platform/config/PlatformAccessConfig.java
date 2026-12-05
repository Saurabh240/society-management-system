package com.gstech.saas.platform.config;

import com.gstech.saas.platform.admin.PlatformPermissionInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class PlatformAccessConfig implements WebMvcConfigurer {

    private final PlatformPermissionInterceptor platformPermissionInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(platformPermissionInterceptor)
                .addPathPatterns("/platform/**", "/subscription", "/subscription/**");
    }
}
