package com.example.hellokitty.adminconfig.security;

import com.example.hellokitty.adminconfig.auth.AdminConsoleLoginAccount;
import com.example.hellokitty.adminconfig.repository.AdminAccessRepository;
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
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 管理后台 Bearer JWT 鉴权过滤器。
 */
@Component
public class AdminConsoleJwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AdminConsoleJwtTokenService jwtTokenService;

    private final AdminConsoleTokenStore tokenStore;

    private final AdminAccessRepository adminAccessRepository;

    private final AdminConsolePermissionService permissionService;

    private final AdminConsoleSecurityProperties properties;

    private final AdminConsoleSecurityResponseWriter responseWriter;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public AdminConsoleJwtAuthenticationFilter(
            AdminConsoleJwtTokenService jwtTokenService,
            AdminConsoleTokenStore tokenStore,
            AdminAccessRepository adminAccessRepository,
            AdminConsolePermissionService permissionService,
            AdminConsoleSecurityProperties properties,
            AdminConsoleSecurityResponseWriter responseWriter
    ) {
        this.jwtTokenService = jwtTokenService;
        this.tokenStore = tokenStore;
        this.adminAccessRepository = adminAccessRepository;
        this.permissionService = permissionService;
        this.properties = properties;
        this.responseWriter = responseWriter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (AdminConsoleSecurityConfiguration.isPublicCrmEntryRead(request)) {
            return true;
        }
        if (AdminConsoleSecurityConfiguration.isPublicMiniProgramAnnualCardRead(request)) {
            return true;
        }
        String path = request.getRequestURI();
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
            responseWriter.write(response, HttpStatus.UNAUTHORIZED, "ADMIN_AUTH_TOKEN_MISSING", "缺少控制台登录令牌");
            return;
        }

        try {
            AdminConsoleUser tokenUser = jwtTokenService.parse(authorization.substring(BEARER_PREFIX.length()));
            if (tokenStore.isBlacklisted(tokenUser.tokenId())) {
                throw new BizException("ADMIN_AUTH_TOKEN_LOGGED_OUT", "控制台登录令牌已登出");
            }

            AdminConsoleLoginAccount account = adminAccessRepository.findLoginAccountByAccountNo(tokenUser.accountNo())
                    .orElseThrow(() -> new BizException("ADMIN_AUTH_ACCOUNT_NOT_FOUND", "控制台账号不存在"));
            if (!"ENABLED".equals(account.status())) {
                throw new BizException("ADMIN_AUTH_ACCOUNT_DISABLED", "控制台账号已禁用");
            }

            AdminConsoleUser user = new AdminConsoleUser(
                    account.accountNo(),
                    account.username(),
                    account.displayName(),
                    tokenUser.tokenId(),
                    tokenUser.expiresAt(),
                    account.superAdmin()
            );
            permissionService.verify(user, request.getMethod(), request.getRequestURI());

            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    user,
                    null,
                    List.of()
            );
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            filterChain.doFilter(request, response);
        } catch (BizException exception) {
            HttpStatus status = "ADMIN_AUTH_ACCESS_DENIED".equals(exception.code())
                    ? HttpStatus.FORBIDDEN
                    : HttpStatus.UNAUTHORIZED;
            responseWriter.write(response, status, exception.code(), exception.getMessage());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
