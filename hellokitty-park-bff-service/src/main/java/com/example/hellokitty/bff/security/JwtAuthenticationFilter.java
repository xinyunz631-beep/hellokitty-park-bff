package com.example.hellokitty.bff.security;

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
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * 解析 Authorization Bearer JWT，建立 BFF 当前用户上下文。
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter implements Ordered {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenService jwtTokenService;

    private final AuthTokenStore tokenStore;

    private final MiniProgramSecurityProperties properties;

    private final SecurityResponseWriter responseWriter;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public JwtAuthenticationFilter(
            JwtTokenService jwtTokenService,
            AuthTokenStore tokenStore,
            MiniProgramSecurityProperties properties,
            SecurityResponseWriter responseWriter
    ) {
        this.jwtTokenService = jwtTokenService;
        this.tokenStore = tokenStore;
        this.properties = properties;
        this.responseWriter = responseWriter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (VerifierSecurityPaths.PROTECTED_PATHS.stream().anyMatch(pattern -> pathMatcher.match(pattern, path))) {
            return true;
        }
        return properties.getPublicPaths().stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(authorization) || !authorization.startsWith(BEARER_PREFIX)) {
            responseWriter.write(response, HttpStatus.UNAUTHORIZED, "AUTH_TOKEN_MISSING", "缺少登录令牌");
            return;
        }

        try {
            ParsedAccessToken accessToken = jwtTokenService.parse(authorization.substring(BEARER_PREFIX.length()));
            if (tokenStore.isBlacklisted(accessToken.tokenId())) {
                throw new BizException("AUTH_TOKEN_LOGGED_OUT", "登录令牌已登出");
            }
            RefreshTokenSession session = tokenStore.findAccessTokenSession(accessToken.tokenId())
                    .orElseThrow(() -> new BizException("AUTH_TOKEN_SESSION_EXPIRED", "登录令牌会话已过期"));
            AuthenticatedUser user = new AuthenticatedUser(
                    session.subject(),
                    session.platform(),
                    session.externalUserId(),
                    session.appId(),
                    accessToken.tokenId(),
                    accessToken.expiresAt()
            );
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    user,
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

    /**
     * 返回当前 token 剩余有效期，用于后续需要补充黑名单过期时间的场景。
     */
    public Duration remainingTtl(AuthenticatedUser user) {
        return Duration.between(Instant.now(), user.expiresAt());
    }

    @Override
    public int getOrder() {
        return 30;
    }
}
