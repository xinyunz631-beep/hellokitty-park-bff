package com.example.hellokitty.bff.service.auth;

import com.example.hellokitty.bff.auth.AuthTokenResponse;
import com.example.hellokitty.bff.auth.LogoutRequest;
import com.example.hellokitty.bff.auth.MiniProgramMemberInfoView;
import com.example.hellokitty.bff.auth.MiniProgramMemberStatusResponse;
import com.example.hellokitty.bff.auth.MiniProgramLoginRequest;
import com.example.hellokitty.bff.auth.MiniProgramPhoneAuthorizeRequest;
import com.example.hellokitty.bff.auth.MiniProgramPhoneAuthorizeResponse;
import com.example.hellokitty.bff.auth.TokenRefreshRequest;
import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.crm.BffCrmViews;
import com.example.hellokitty.bff.miniprogram.MiniProgramIdentity;
import com.example.hellokitty.bff.miniprogram.MiniProgramIdentityClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPhoneCredential;
import com.example.hellokitty.bff.miniprogram.MiniProgramPhoneNumber;
import com.example.hellokitty.bff.security.AuthTokenStore;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.security.IssuedAccessToken;
import com.example.hellokitty.bff.security.JwtTokenService;
import com.example.hellokitty.bff.security.MiniProgramSecurityProperties;
import com.example.hellokitty.bff.security.RefreshTokenSession;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileUpdateRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 小程序登录、刷新令牌和登出逻辑。
 */
@Service
public class MiniProgramAuthService {

    private static final Logger log = LoggerFactory.getLogger(MiniProgramAuthService.class);

    private static final String TOKEN_TYPE = "Bearer";

    private static final String LEGACY_MEMBER_PREFIX = "LEGACY_";

    private final MiniProgramIdentityClient identityClient;

    private final JwtTokenService jwtTokenService;

    private final AuthTokenStore tokenStore;

    private final MemberClient memberClient;

    private final PromotionClient promotionClient;

    private final MiniProgramSecurityProperties properties;

    public MiniProgramAuthService(
            MiniProgramIdentityClient identityClient,
            JwtTokenService jwtTokenService,
            AuthTokenStore tokenStore,
            MemberClient memberClient,
            PromotionClient promotionClient,
            MiniProgramSecurityProperties properties
    ) {
        this.identityClient = identityClient;
        this.jwtTokenService = jwtTokenService;
        this.tokenStore = tokenStore;
        this.memberClient = memberClient;
        this.promotionClient = promotionClient;
        this.properties = properties;
    }

    /**
     * 使用小程序 code 换取 BFF 自有登录态。
     */
    public AuthTokenResponse login(MiniProgramLoginRequest request) {
        MiniProgramIdentity identity = identityClient.exchangeCode(request.platform(), request.appId(), request.code());
        String subject = identity.platform().name().toLowerCase() + ":session:" + jwtTokenService.randomBase64Url(18);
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
        tokenStore.deleteAccessTokenSession(user.tokenId());
        tokenStore.deleteSignSecret(user.tokenId());
        tokenStore.blacklist(user.tokenId(), Duration.between(Instant.now(), user.expiresAt()));
        tokenStore.markMemberLoggedOut(
                user.platform().name(),
                user.appId(),
                user.externalUserId(),
                properties.getJwt().getRefreshTokenTtl()
        );
    }

    /**
     * 查询当前 token 是否已经关联到带手机号的会员资料。
     */
    public MiniProgramMemberStatusResponse memberStatus(AuthenticatedUser user) {
        if (isMemberLoggedOut(user)) {
            return new MiniProgramMemberStatusResponse(false, null, null);
        }
        CrmMemberProfileView profile = queryProfile(user);
        if (profile == null || !StringUtils.hasText(profile.phone())) {
            return new MiniProgramMemberStatusResponse(false, null, null);
        }
        return new MiniProgramMemberStatusResponse(true, toMemberInfo(profile), currentNewUserGift(profile));
    }

    /**
     * 使用小程序手机号授权凭证换取手机号，并写入当前会员资料。
     */
    public MiniProgramPhoneAuthorizeResponse authorizePhone(
            AuthenticatedUser user,
            MiniProgramPhoneAuthorizeRequest request
    ) {
        CrmMemberProfileView beforeProfile = queryProfile(user);
        MiniProgramPhoneNumber phoneNumber = identityClient.getPhoneNumber(
                user.platform(),
                user.appId(),
                new MiniProgramPhoneCredential(
                        request == null ? null : request.code(),
                        request == null ? null : request.response(),
                        request == null ? null : request.encryptedData(),
                        request == null ? null : request.sign(),
                        request == null ? null : request.signType()
                )
        );

        String profilePhone = phoneNumber.profilePhone();
        if (!StringUtils.hasText(profilePhone)) {
            throw new BizException("MINI_PROGRAM_PHONE_MISSING", "小程序手机号授权未返回可绑定手机号");
        }

        if (beforeProfile == null || !StringUtils.hasText(beforeProfile.memberNo())) {
            beforeProfile = ensureProfile(user);
        }
        ApiResponse<CrmMemberProfileView> response = memberClient.updateProfile(new CrmMemberProfileSaveRequest(
                identity(user),
                new CrmMemberProfileUpdateRequest(
                        null,
                        null,
                        profilePhone,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null
                )
        ));
        if (response == null || !response.success() || response.data() == null) {
            throw new BizException(
                    response == null ? "CRM_MEMBER_PROFILE_UPDATE_FAILED" : firstText(response.code(), "CRM_MEMBER_PROFILE_UPDATE_FAILED"),
                    response == null
                            ? "绑定手机号后会员资料更新失败"
                            : firstText(response.message(), "绑定手机号后会员资料更新失败")
            );
        }

        CrmMemberProfileView profile = response.data();
        tokenStore.clearMemberLoggedOut(user.platform().name(), user.appId(), user.externalUserId());
        boolean phoneWasUnbound = beforeProfile == null || !StringUtils.hasText(beforeProfile.phone());
        boolean memberSwitched = isMemberProfileSwitched(beforeProfile, profile);
        boolean legacyProfileAutoBound = phoneWasUnbound && memberSwitched && isLegacyMemberProfile(profile);
        boolean registeredNow = (phoneWasUnbound || memberSwitched) && !legacyProfileAutoBound;
        Map<String, Object> newUserGift = phoneAuthorizeNewUserGift(profile, registeredNow, legacyProfileAutoBound);
        return new MiniProgramPhoneAuthorizeResponse(
                phoneNumber.platform(),
                phoneNumber.phoneNumber(),
                phoneNumber.purePhoneNumber(),
                phoneNumber.countryCode(),
                BffCrmViews.profile(profile),
                true,
                registeredNow,
                newUserGift
        );
    }

    private Map<String, Object> phoneAuthorizeNewUserGift(
            CrmMemberProfileView profile,
            boolean registeredNow,
            boolean legacyProfileAutoBound
    ) {
        if (legacyProfileAutoBound) {
            return null;
        }
        try {
            return registeredNow
                    ? triggerNewUserGift(profile)
                    : currentNewUserGift(profile);
        } catch (RuntimeException exception) {
            log.warn(
                    "bff.auth.phone.authorize.new-user-gift-skipped memberNo={} registeredNow={} legacyProfileAutoBound={} errorType={} message={}",
                    profile == null ? null : profile.memberNo(),
                    registeredNow,
                    legacyProfileAutoBound,
                    exception.getClass().getSimpleName(),
                    exception.getMessage()
            );
            return null;
        }
    }

    private CrmMemberProfileView ensureProfile(AuthenticatedUser user) {
        ApiResponse<CrmMemberProfileView> response = memberClient.profile(identity(user));
        if (response == null || !response.success() || response.data() == null) {
            throw new BizException(
                    response == null
                            ? "CRM_MEMBER_PROFILE_UNAVAILABLE"
                            : firstText(response.code(), "CRM_MEMBER_PROFILE_QUERY_FAILED"),
                    response == null ? "会员资料服务暂不可用" : firstText(response.message(), "查询会员资料失败")
            );
        }
        return response.data();
    }

    private boolean isMemberProfileSwitched(CrmMemberProfileView beforeProfile, CrmMemberProfileView profile) {
        return beforeProfile != null
                && profile != null
                && StringUtils.hasText(beforeProfile.memberNo())
                && StringUtils.hasText(profile.memberNo())
                && !beforeProfile.memberNo().equals(profile.memberNo());
    }

    private boolean isLegacyMemberProfile(CrmMemberProfileView profile) {
        return profile != null
                && StringUtils.hasText(profile.memberNo())
                && profile.memberNo().startsWith(LEGACY_MEMBER_PREFIX);
    }

    public Map<String, Object> currentNewUserGift(AuthenticatedUser user) {
        if (isMemberLoggedOut(user)) {
            return null;
        }
        CrmMemberProfileView profile = queryProfile(user);
        if (profile == null || !StringUtils.hasText(profile.phone())) {
            return null;
        }
        return currentNewUserGift(profile);
    }

    public Map<String, Object> confirmNewUserGift(AuthenticatedUser user, String activityId, Map<String, Object> payload) {
        CrmMemberProfileView profile = requireBoundProfile(user);
        Map<String, Object> request = payload == null ? new LinkedHashMap<>() : new LinkedHashMap<>(payload);
        request.put("memberNo", profile.memberNo());
        request.putIfAbsent("operator", "miniProgram");
        ApiResponse<Map<String, Object>> response = promotionClient.confirmNewUserGift(activityId, request);
        if (response == null || !response.success()) {
            throw new BizException(
                    response == null ? "BFF_NEW_USER_GIFT_CONFIRM_FAILED" : firstText(response.code(), "BFF_NEW_USER_GIFT_CONFIRM_FAILED"),
                    response == null ? "确认新人礼失败" : firstText(response.message(), "确认新人礼失败")
            );
        }
        return response.data();
    }

    public boolean isMemberLoggedOut(AuthenticatedUser user) {
        if (user == null) {
            return false;
        }
        return tokenStore.isMemberLoggedOut(user.platform().name(), user.appId(), user.externalUserId());
    }

    private AuthTokenResponse issueTokenPair(RefreshTokenSession session) {
        IssuedAccessToken accessToken = jwtTokenService.issue(session.subject());

        String refreshToken = jwtTokenService.randomBase64Url(48);
        String signSecret = jwtTokenService.randomBase64Url(32);
        tokenStore.saveAccessTokenSession(
                accessToken.tokenId(),
                new RefreshTokenSession(
                        session.subject(),
                        session.platform(),
                        session.externalUserId(),
                        session.appId(),
                        accessToken.expiresAt()
                ),
                properties.getJwt().getAccessTokenTtl()
        );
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

    private CrmMemberIdentity identity(AuthenticatedUser user) {
        return new CrmMemberIdentity(
                user.platform().name(),
                user.appId(),
                user.externalUserId()
        );
    }

    private MiniProgramMemberInfoView toMemberInfo(CrmMemberProfileView profile) {
        return new MiniProgramMemberInfoView(
                profile.nickName(),
                profile.avatarUrl(),
                profile.phone(),
                profile.birthday(),
                profile.gender(),
                profile.levelCode(),
                profile.levelName(),
                profile.levelNo(),
                profile.badgeColor(),
                profile.iconUrl(),
                profile.growthValue(),
                profile.status()
        );
    }

    private String firstText(String first, String second) {
        return StringUtils.hasText(first) ? first : second;
    }

    private CrmMemberProfileView queryProfile(AuthenticatedUser user) {
        ApiResponse<CrmMemberProfileView> response = memberClient.findProfile(identity(user));
        if (response == null) {
            throw new BizException("CRM_MEMBER_PROFILE_UNAVAILABLE", "会员资料服务暂不可用");
        }
        if (!response.success()) {
            throw new BizException(
                    firstText(response.code(), "CRM_MEMBER_PROFILE_QUERY_FAILED"),
                    firstText(response.message(), "查询会员资料失败")
            );
        }
        return response.data();
    }

    private CrmMemberProfileView requireBoundProfile(AuthenticatedUser user) {
        if (isMemberLoggedOut(user)) {
            throw new BizException("BFF_MEMBER_LOGGED_OUT", "当前用户已退出会员，请重新授权手机号后继续");
        }
        CrmMemberProfileView profile = queryProfile(user);
        if (profile == null || !StringUtils.hasText(profile.phone()) || !StringUtils.hasText(profile.memberNo())) {
            throw new BizException("BFF_NEW_USER_GIFT_MEMBER_REQUIRED", "当前登录态还未绑定会员手机号");
        }
        return profile;
    }

    private Map<String, Object> currentNewUserGift(CrmMemberProfileView profile) {
        if (profile == null || !StringUtils.hasText(profile.memberNo()) || isLegacyMemberProfile(profile)) {
            return null;
        }
        ApiResponse<Map<String, Object>> response = promotionClient.currentNewUserGift(profile.memberNo());
        if (response == null) {
            throw new BizException("BFF_NEW_USER_GIFT_UNAVAILABLE", "新人礼服务暂不可用");
        }
        if (!response.success()) {
            throw new BizException(
                    firstText(response.code(), "BFF_NEW_USER_GIFT_QUERY_FAILED"),
                    firstText(response.message(), "查询新人礼失败")
            );
        }
        return response.data();
    }

    private Map<String, Object> triggerNewUserGift(CrmMemberProfileView profile) {
        if (profile == null || !StringUtils.hasText(profile.memberNo())) {
            return null;
        }
        ApiResponse<Map<String, Object>> response = promotionClient.triggerNewUserGift(Map.of(
                "memberNo", profile.memberNo(),
                "triggerScene", "register",
                "operator", "miniProgram"
        ));
        if (response == null) {
            throw new BizException("BFF_NEW_USER_GIFT_UNAVAILABLE", "新人礼服务暂不可用");
        }
        if (!response.success()) {
            throw new BizException(
                    firstText(response.code(), "BFF_NEW_USER_GIFT_TRIGGER_FAILED"),
                    firstText(response.message(), "触发新人礼失败")
            );
        }
        return response.data();
    }
}
