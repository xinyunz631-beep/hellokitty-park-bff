package com.example.hellokitty.bff.security;

import com.example.hellokitty.common.error.BizException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 对高风险 BFF 接口进行请求签名校验。
 */
@Component
public class ApiSignatureFilter extends OncePerRequestFilter implements Ordered {

    private final ApiSignatureService signatureService;

    private final SecurityResponseWriter responseWriter;

    public ApiSignatureFilter(ApiSignatureService signatureService, SecurityResponseWriter responseWriter) {
        this.signatureService = signatureService;
        this.responseWriter = responseWriter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !signatureService.shouldVerify(request);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            responseWriter.write(response, HttpStatus.UNAUTHORIZED, "AUTH_TOKEN_MISSING", "缺少登录令牌");
            return;
        }

        CachedBodyHttpServletRequest cachedRequest = new CachedBodyHttpServletRequest(request);
        try {
            signatureService.verify(cachedRequest, user);
            filterChain.doFilter(cachedRequest, response);
        } catch (BizException exception) {
            responseWriter.write(response, HttpStatus.UNAUTHORIZED, exception.code(), exception.getMessage());
        }
    }

    @Override
    public int getOrder() {
        return 40;
    }
}
