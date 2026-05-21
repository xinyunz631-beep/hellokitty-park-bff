package com.example.hellokitty.bff.service.auth;

import com.example.hellokitty.bff.auth.AuthTokenResponse;
import com.example.hellokitty.bff.auth.LogoutRequest;
import com.example.hellokitty.bff.auth.MiniProgramLoginRequest;
import com.example.hellokitty.bff.auth.TokenRefreshRequest;

import com.example.hellokitty.bff.miniprogram.MiniProgramIdentity;
import com.example.hellokitty.bff.miniprogram.MiniProgramIdentityClient;
import com.example.hellokitty.bff.security.AuthTokenStore;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.security.IssuedAccessToken;
import com.example.hellokitty.bff.security.JwtTokenService;
import com.example.hellokitty.bff.security.MiniProgramSecurityProperties;
import com.example.hellokitty.bff.security.RefreshTokenSession;
import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;

/**
 * 小程序登录、刷新令牌和登出逻辑。
 */
@Service
public class MiniProgramAuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final MiniProgramIdentityClient identityClient;

    private final JwtTokenService jwtTokenService;

    private final AuthTokenStore tokenStore;

    private final MiniProgramSecurityProperties properties;

    public MiniProgramAuthService(
            MiniProgramIdentityClient identityClient,
            JwtTokenService jwtTokenService,
            AuthTokenStore tokenStore,
            MiniProgramSecurityProperties properties
    ) {
        this.identityClient = identityClient;
        this.jwtTokenService = jwtTokenService;
        this.tokenStore = tokenStore;
        this.properties = properties;
    }

    /**
     * 使用小程序 code 换取 BFF 自有登录态。
     */
    public AuthTokenResponse login(MiniProgramLoginRequest request) {
        MiniProgramIdentity identity = identityClient.exchangeCode(request.platform(), request.appId(), request.code());
        String subject = identity.platform().name().toLowerCase() + ":" + identity.externalUserId();
        RefreshTokenSession session = new RefreshTokenSession(
                subject,
                identity.platform(),
                identity.externalUserId(),
                identity.appId(),
                Instant.now().plus(properties.getJwt().getRefreshTokenTtl())
        );
        return issueTokenPair(session);
    }

    /**
     * 使用 refreshToken 轮换新的登录态。
     */
    public AuthTokenResponse refresh(TokenRefreshRequest request) {
        RefreshTokenSession session = tokenStore.findRefreshToken(request.refreshToken())
                .orElseThrow(() -> new BizException("AUTH_REFRESH_TOKEN_INVALID", "刷新令牌无效或已过期"));
        if (!session.expiresAt().isAfter(Instant.now())) {
            tokenStore.deleteRefreshToken(request.refreshToken());
            throw new BizException("AUTH_REFRESH_TOKEN_EXPIRED", "刷新令牌已过期");
        }

        tokenStore.deleteRefreshToken(request.refreshToken());
        RefreshTokenSession rotated = new RefreshTokenSession(
                session.subject(),
                session.platform(),
                session.externalUserId(),
                session.appId(),
                Instant.now().plus(properties.getJwt().getRefreshTokenTtl())
        );
        return issueTokenPair(rotated);
    }

    /**
     * 登出当前 accessToken，可选失效 refreshToken。
     */
    public void logout(AuthenticatedUser user, LogoutRequest request) {
        if (request != null && StringUtils.hasText(request.refreshToken())) {
            tokenStore.deleteRefreshToken(request.refreshToken());
        }
        tokenStore.deleteSignSecret(user.tokenId());
        tokenStore.blacklist(user.tokenId(), Duration.between(Instant.now(), user.expiresAt()));
    }

    private AuthTokenResponse issueTokenPair(RefreshTokenSession session) {
        IssuedAccessToken accessToken = jwtTokenService.issue(
                session.subject(),
                session.platform(),
                session.externalUserId(),
                session.appId()
        );

        String refreshToken = jwtTokenService.randomBase64Url(48);
        String signSecret = jwtTokenService.randomBase64Url(32);
        tokenStore.saveRefreshToken(refreshToken, session, properties.getJwt().getRefreshTokenTtl());
        tokenStore.saveSignSecret(
                accessToken.tokenId(),
                signSecret,
                properties.getJwt().getAccessTokenTtl().plus(properties.getSignature().getWindow())
        );

        return new AuthTokenResponse(
                TOKEN_TYPE,
                accessToken.token(),
                properties.getJwt().getAccessTokenTtl().toSeconds(),
                refreshToken,
                properties.getJwt().getRefreshTokenTtl().toSeconds(),
                signSecret
        );
    }
}
