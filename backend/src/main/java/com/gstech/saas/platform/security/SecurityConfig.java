package com.gstech.saas.platform.security;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.gstech.saas.platform.tenant.multitenancy.TenantFilter;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Value("${jwt.secret}")
    private String jwtSecret;

    // Comma-separated list of browser origins allowed to call the API. The default
    // covers the Vite dev server, CRA-style :3000, and the nginx container on :80.
    // Set app.cors.allowed-origins (or APP_CORS_ALLOWED_ORIGINS) in each environment.
    @Value("${app.cors.allowed-origins:http://localhost:5173,http://localhost:3000,http://localhost}")
    private List<String> allowedOrigins;

    private final TenantFilter tenantFilter;
    private final JwtFilter jwtFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(
                        session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Public
                        .requestMatchers(
                                "/users/register",
                                "/users/login",
                                "/users/refresh",
                                "/users/reset-password",      // token-authenticated; caller has no JWT yet
                                "/users/check-company",       // NEW: company name availability check
                                "/public/**",                 // book-a-demo form on the landing page
                                "/stripe/webhook",            // Stripe -> us, verified by signature
                                "/v3/api-docs/**",
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/swagger-resources/**",
                                "/swagger/**",
                                "/webjars/**",
                                "/actuator/**")
                        .permitAll()

                        // Plan endpoints — any authenticated tenant user
                        .requestMatchers("/api/v1/plan/**").authenticated()

                        // Platform admin only
                        .requestMatchers("/platform/**").hasRole("PLATFORM_ADMIN")
                        .requestMatchers("/tenant/admin/**").hasAnyRole("TENANT_ADMIN")

                        // Tenant Manager endpoints
                        .requestMatchers("/tenant/manager/**").hasAnyRole("TENANT_ADMIN", "MANAGER")

                        // Tenant View endpoints
                        .requestMatchers("/tenant/view/**").hasAnyRole("TENANT_ADMIN", "MANAGER", "VIEWER")

                        // User management — admins only (a VIEWER used to be able to
                        // invite admins and delete users).
                        .requestMatchers("/users/logout", "/users/roles", "/users/me", "/users/me/**").authenticated()
                        .requestMatchers("/users", "/users/**").hasAnyRole("TENANT_ADMIN", "PLATFORM_ADMIN")

                        // Business API: every authenticated tenant user may read;
                        // only TENANT_ADMIN / MANAGER may create, change or delete.
                        .requestMatchers("/api/v1/help/**").authenticated()
                        // every user manages their own notification preferences
                        .requestMatchers("/api/v1/tasks/notification-settings").authenticated()
                        .requestMatchers("/api/v1/tenant-roles/me").authenticated()
                        .requestMatchers("/api/v1/tenant-roles", "/api/v1/tenant-roles/**").hasAnyRole("TENANT_ADMIN", "PLATFORM_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/**").authenticated()
                        .requestMatchers("/api/v1/**").hasAnyRole("TENANT_ADMIN", "MANAGER", "PLATFORM_ADMIN")

                        // Changing a tenant's subscription is a platform-admin action
                        .requestMatchers(HttpMethod.POST, "/subscription").hasRole("PLATFORM_ADMIN")

                        // Anything else (e.g. GET /subscription) — any authenticated user
                        .anyRequest().authenticated())
                .addFilterBefore(tenantFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(jwtFilter, TenantFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}