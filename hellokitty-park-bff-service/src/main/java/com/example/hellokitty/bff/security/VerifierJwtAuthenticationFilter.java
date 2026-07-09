package com.example.hellokitty.bff.security;

import com.example.hellokitty.bff.verifier.VerifierJwtTokenService;
import com.example.hellokitty.common.error.BizException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 商米核销应用 Bearer JWT 鉴权过滤器，校验 admin-config 签发的 accessToken。
 */
@Component
public class VerifierJwtAuthenticationFilter extends OncePerRequestFilter implements Ordered {

    private static final String BEARER_PREFIX = "Bearer ";

    private final VerifierJwtTokenService jwtTokenService;

    private final SecurityResponseWriter responseWriter;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public VerifierJwtAuthenticationFilter(
            VerifierJwtTokenService jwtTokenService,
            SecurityResponseWriter responseWriter
    ) {
        this.jwtTokenService = jwtTokenService;
        this.responseWriter = responseWriter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        return VerifierSecurityPaths.PROTECTED_PATHS.stream()
                .noneMatch(pattern -> pathMatcher.match(pattern, path));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(authorization) || !authorization.startsWith(BEARER_PREFIX)) {
            responseWriter.write(response, HttpStatus.UNAUTHORIZED, "VERIFIER_AUTH_TOKEN_MISSING", "缺少核销登录令牌");
            return;
        }

        try {
            AuthenticatedVerifier verifier = jwtTokenService.parse(authorization.substring(BEARER_PREFIX.length()));
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    verifier,
                    null,
                    List.of()
            );
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            filterChain.doFilter(request, response);
        } catch (BizException exception) {
            responseWriter.write(response, HttpStatus.UNAUTHORIZED, exception.code(), exception.getMessage());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Override
    public int getOrder() {
        return 20;
    }
}
