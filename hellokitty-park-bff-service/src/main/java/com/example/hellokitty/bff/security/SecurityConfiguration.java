package com.example.hellokitty.bff.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * BFF API 安全过滤链。
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(MiniProgramSecurityProperties.class)
public class SecurityConfiguration {

    /**
     * 配置无状态 JWT 鉴权和高风险接口签名校验。
     */
    @Bean
    public SecurityFilterChain bffSecurityFilterChain(
            HttpSecurity http,
            MiniProgramSecurityProperties properties,
            VerifierJwtAuthenticationFilter verifierJwtAuthenticationFilter,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            InternalApiBlockFilter internalApiBlockFilter,
            ApiSignatureFilter apiSignatureFilter,
            SecurityResponseWriter responseWriter
    ) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> {
                    properties.getPublicPaths().forEach(path -> authorize.requestMatchers(path).permitAll());
                    VerifierSecurityPaths.PROTECTED_PATHS.forEach(path -> authorize.requestMatchers(path).authenticated());
                    authorize.anyRequest().authenticated();
                })
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint((request, response, authException) ->
                                responseWriter.write(response, HttpStatus.UNAUTHORIZED, "AUTH_TOKEN_MISSING", "缺少登录令牌"))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                responseWriter.write(response, HttpStatus.FORBIDDEN, "AUTH_ACCESS_DENIED", "没有接口访问权限")))
                .addFilterBefore(internalApiBlockFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(verifierJwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(apiSignatureFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
