package com.example.hellokitty.bff.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Blocks service-layer API paths from being used as front-facing BFF routes.
 */
@Component
public class InternalApiBlockFilter extends OncePerRequestFilter implements Ordered {

    private static final List<String> BLOCKED_PATHS = List.of(
            "/api/member/**",
            "/api/order/**",
            "/api/promotion/**",
            "/api/pay/**",
            "/api/menu/**",
            "/api/xxl-job/**"
    );

    private final SecurityResponseWriter responseWriter;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public InternalApiBlockFilter(SecurityResponseWriter responseWriter) {
        this.responseWriter = responseWriter;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (BLOCKED_PATHS.stream().anyMatch(pattern -> pathMatcher.match(pattern, path))) {
            responseWriter.write(response, HttpStatus.NOT_FOUND, "BFF_ROUTE_NOT_FOUND", "接口不存在");
            return;
        }

        filterChain.doFilter(request, response);
    }

    @Override
    public int getOrder() {
        return 10;
    }
}
