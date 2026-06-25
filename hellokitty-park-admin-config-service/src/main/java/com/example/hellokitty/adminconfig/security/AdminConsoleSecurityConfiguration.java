package com.example.hellokitty.adminconfig.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * 管理后台 API 安全过滤链。
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AdminConsoleSecurityProperties.class)
public class AdminConsoleSecurityConfiguration {

    @Bean
    public SecurityFilterChain adminConfigSecurityFilterChain(
            HttpSecurity http,
            AdminConsoleSecurityProperties properties,
            AdminConsoleJwtAuthenticationFilter jwtAuthenticationFilter,
            AdminConsoleSecurityResponseWriter responseWriter
    ) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> {
                    authorize.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
                    authorize.requestMatchers(AdminConsoleSecurityConfiguration::isPublicCrmEntryRead).permitAll();
                    authorize.requestMatchers(AdminConsoleSecurityConfiguration::isPublicMiniProgramAnnualCardRead).permitAll();
                    properties.getPublicPaths().forEach(path -> authorize.requestMatchers(path).permitAll());
                    authorize.anyRequest().authenticated();
                })
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint((request, response, authException) ->
                                responseWriter.write(response, HttpStatus.UNAUTHORIZED,
                                        "ADMIN_AUTH_TOKEN_MISSING", "缺少控制台登录令牌"))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                responseWriter.write(response, HttpStatus.FORBIDDEN,
                                        "ADMIN_AUTH_ACCESS_DENIED", "没有控制台接口访问权限")))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    static boolean isPublicCrmEntryRead(HttpServletRequest request) {
        if (!HttpMethod.GET.matches(request.getMethod())) {
            return false;
        }
        String path = request.getServletPath();
        if (path == null || path.isBlank()) {
            path = request.getRequestURI();
            String contextPath = request.getContextPath();
            if (contextPath != null && !contextPath.isBlank() && path.startsWith(contextPath)) {
                path = path.substring(contextPath.length());
            }
        }
        String permissionPath = AdminConsolePermissionService.normalizePermissionPath(path);
        return permissionPath.equals("/api/admin-config/crm/entries/items/active")
                || permissionPath.startsWith("/api/admin-config/crm/entries/items/");
    }

    static boolean isPublicMiniProgramAnnualCardRead(HttpServletRequest request) {
        if (!HttpMethod.GET.matches(request.getMethod())) {
            return false;
        }
        String path = requestPath(request);
        String permissionPath = AdminConsolePermissionService.normalizePermissionPath(path);
        return permissionPath.equals("/api/admin-config/mini-program/members/annual-cards")
                || permissionPath.startsWith("/api/admin-config/mini-program/members/annual-cards/");
    }

    private static String requestPath(HttpServletRequest request) {
        String path = request.getServletPath();
        if (path == null || path.isBlank()) {
            path = request.getRequestURI();
            String contextPath = request.getContextPath();
            if (contextPath != null && !contextPath.isBlank() && path.startsWith(contextPath)) {
                path = path.substring(contextPath.length());
            }
        }
        return path;
    }
}
