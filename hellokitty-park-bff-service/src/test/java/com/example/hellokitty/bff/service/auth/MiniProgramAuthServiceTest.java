package com.example.hellokitty.bff.service.auth;

import com.example.hellokitty.bff.auth.LogoutRequest;
import com.example.hellokitty.bff.auth.MiniProgramPhoneAuthorizeRequest;
import com.example.hellokitty.bff.auth.MiniProgramPhoneAuthorizeResponse;
import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.client.PromotionClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramIdentityClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPhoneCredential;
import com.example.hellokitty.bff.miniprogram.MiniProgramPhoneNumber;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.security.AuthTokenStore;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.security.JwtTokenService;
import com.example.hellokitty.bff.security.MiniProgramSecurityProperties;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MiniProgramAuthServiceTest {

    @Test
    void logoutShouldMarkCurrentOpenIdAsMemberLoggedOut() {
        AuthTokenStore tokenStore = mock(AuthTokenStore.class);
        MiniProgramSecurityProperties properties = new MiniProgramSecurityProperties();
        MiniProgramAuthService service = new MiniProgramAuthService(
                mock(MiniProgramIdentityClient.class),
                mock(JwtTokenService.class),
                tokenStore,
                mock(MemberClient.class),
                mock(PromotionClient.class),
                properties
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "hkp-session-logout",
                MiniProgramPlatform.WECHAT,
                "hkp-openid-logout",
                "wx-hkp-app",
                "hkp-token-logout",
                Instant.now().plusSeconds(1800)
        );

        service.logout(user, new LogoutRequest("hkp-refresh-logout"));

        verify(tokenStore).markMemberLoggedOut(
                eq(MiniProgramPlatform.WECHAT.name()),
                eq("wx-hkp-app"),
                eq("hkp-openid-logout"),
                eq(properties.getJwt().getRefreshTokenTtl())
        );
    }

    @Test
    void authorizePhoneShouldTriggerNewUserGiftWhenAuthorizedPhoneSwitchesMember() {
        MiniProgramIdentityClient identityClient = mock(MiniProgramIdentityClient.class);
        MemberClient memberClient = mock(MemberClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        AuthTokenStore tokenStore = mock(AuthTokenStore.class);
        MiniProgramAuthService service = new MiniProgramAuthService(
                identityClient,
                mock(JwtTokenService.class),
                tokenStore,
                memberClient,
                promotionClient,
                new MiniProgramSecurityProperties()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "hkp-session-phone-switch",
                MiniProgramPlatform.WECHAT,
                "hkp-openid-phone-switch",
                "wx-hkp-app",
                "hkp-token-phone-switch",
                Instant.now().plusSeconds(1800)
        );
        CrmMemberProfileView beforeProfile = profile("MBR_HKP_PHONE_134", "13451896732");
        CrmMemberProfileView switchedProfile = profile("MBR_HKP_PHONE_153", "15366055126");
        Map<String, Object> newGift = Map.of("activityId", "NEW_USER_GIFT", "couponCount", 5);
        when(memberClient.findProfile(any(CrmMemberIdentity.class))).thenReturn(ApiResponse.ok(beforeProfile));
        when(identityClient.getPhoneNumber(
                any(MiniProgramPlatform.class),
                any(String.class),
                any(MiniProgramPhoneCredential.class)
        )).thenReturn(new MiniProgramPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx-hkp-app",
                "15366055126",
                "15366055126",
                "86"
        ));
        when(memberClient.updateProfile(any(CrmMemberProfileSaveRequest.class))).thenReturn(ApiResponse.ok(switchedProfile));
        when(promotionClient.triggerNewUserGift(anyMap())).thenReturn(ApiResponse.ok(newGift));

        MiniProgramPhoneAuthorizeResponse response = service.authorizePhone(
                user,
                new MiniProgramPhoneAuthorizeRequest("hkp-phone-code", null, null, null, null)
        );

        assertThat(response.registeredNow()).isTrue();
        assertThat(response.newUserGift()).containsEntry("couponCount", 5);
        verify(promotionClient).triggerNewUserGift(argThat(payload ->
                "MBR_HKP_PHONE_153".equals(payload.get("memberNo"))
                        && "register".equals(payload.get("triggerScene"))
        ));
        verify(tokenStore).clearMemberLoggedOut(
                MiniProgramPlatform.WECHAT.name(),
                "wx-hkp-app",
                "hkp-openid-phone-switch"
        );
    }

    @Test
    void authorizePhoneShouldSucceedWhenNewUserGiftTriggerFails() {
        MiniProgramIdentityClient identityClient = mock(MiniProgramIdentityClient.class);
        MemberClient memberClient = mock(MemberClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        AuthTokenStore tokenStore = mock(AuthTokenStore.class);
        MiniProgramAuthService service = new MiniProgramAuthService(
                identityClient,
                mock(JwtTokenService.class),
                tokenStore,
                memberClient,
                promotionClient,
                new MiniProgramSecurityProperties()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "hkp-session-gift-fallback",
                MiniProgramPlatform.WECHAT,
                "hkp-openid-gift-fallback",
                "wx-hkp-app",
                "hkp-token-gift-fallback",
                Instant.now().plusSeconds(1800)
        );
        CrmMemberProfileView beforeProfile = profile("MBR_HKP_PHONE_134", "13451896732");
        CrmMemberProfileView switchedProfile = profile("MBR_HKP_PHONE_153", "15366055126");
        when(memberClient.findProfile(any(CrmMemberIdentity.class))).thenReturn(ApiResponse.ok(beforeProfile));
        when(identityClient.getPhoneNumber(
                any(MiniProgramPlatform.class),
                any(String.class),
                any(MiniProgramPhoneCredential.class)
        )).thenReturn(new MiniProgramPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx-hkp-app",
                "15366055126",
                "15366055126",
                "86"
        ));
        when(memberClient.updateProfile(any(CrmMemberProfileSaveRequest.class))).thenReturn(ApiResponse.ok(switchedProfile));
        when(promotionClient.triggerNewUserGift(anyMap()))
                .thenThrow(new RuntimeException("ADMIN_MARKETING_MEMBER_NOT_FOUND"));

        MiniProgramPhoneAuthorizeResponse response = service.authorizePhone(
                user,
                new MiniProgramPhoneAuthorizeRequest("hkp-phone-code", null, null, null, null)
        );

        assertThat(response.isRegister()).isTrue();
        assertThat(response.registeredNow()).isTrue();
        assertThat(response.newUserGift()).isNull();
        verify(promotionClient).triggerNewUserGift(anyMap());
        verify(tokenStore).clearMemberLoggedOut(
                MiniProgramPlatform.WECHAT.name(),
                "wx-hkp-app",
                "hkp-openid-gift-fallback"
        );
    }

    @Test
    void authorizePhoneShouldNotTriggerNewUserGiftWhenLegacyProfileIsAutoBound() {
        MiniProgramIdentityClient identityClient = mock(MiniProgramIdentityClient.class);
        MemberClient memberClient = mock(MemberClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        MiniProgramAuthService service = new MiniProgramAuthService(
                identityClient,
                mock(JwtTokenService.class),
                mock(AuthTokenStore.class),
                memberClient,
                promotionClient,
                new MiniProgramSecurityProperties()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "hkp-session-legacy-bind",
                MiniProgramPlatform.WECHAT,
                "hkp-openid-legacy-bind",
                "wx-hkp-app",
                "hkp-token-legacy-bind",
                Instant.now().plusSeconds(1800)
        );
        CrmMemberProfileView emptyProfile = profile("MBR_HKP_TEMP_001", null);
        CrmMemberProfileView legacyProfile = profile("LEGACY_HKP_MEMBER_001", "15618789180");
        when(memberClient.findProfile(any(CrmMemberIdentity.class))).thenReturn(ApiResponse.ok(null));
        when(memberClient.profile(any(CrmMemberIdentity.class))).thenReturn(ApiResponse.ok(emptyProfile));
        when(identityClient.getPhoneNumber(
                any(MiniProgramPlatform.class),
                any(String.class),
                any(MiniProgramPhoneCredential.class)
        )).thenReturn(new MiniProgramPhoneNumber(
                MiniProgramPlatform.WECHAT,
                "wx-hkp-app",
                "15618789180",
                "15618789180",
                "86"
        ));
        when(memberClient.updateProfile(any(CrmMemberProfileSaveRequest.class))).thenReturn(ApiResponse.ok(legacyProfile));

        MiniProgramPhoneAuthorizeResponse response = service.authorizePhone(
                user,
                new MiniProgramPhoneAuthorizeRequest("hkp-phone-code", null, null, null, null)
        );

        assertThat(response.registeredNow()).isFalse();
        assertThat(response.newUserGift()).isNull();
        verify(memberClient).profile(any(CrmMemberIdentity.class));
        verify(promotionClient, never()).triggerNewUserGift(anyMap());
        verify(promotionClient, never()).currentNewUserGift(any(String.class));
    }

    @Test
    void currentNewUserGiftShouldSkipLegacyMember() {
        MemberClient memberClient = mock(MemberClient.class);
        PromotionClient promotionClient = mock(PromotionClient.class);
        MiniProgramAuthService service = new MiniProgramAuthService(
                mock(MiniProgramIdentityClient.class),
                mock(JwtTokenService.class),
                mock(AuthTokenStore.class),
                memberClient,
                promotionClient,
                new MiniProgramSecurityProperties()
        );
        AuthenticatedUser user = new AuthenticatedUser(
                "hkp-session-legacy-gift",
                MiniProgramPlatform.WECHAT,
                "hkp-openid-legacy-gift",
                "wx-hkp-app",
                "hkp-token-legacy-gift",
                Instant.now().plusSeconds(1800)
        );
        when(memberClient.findProfile(any(CrmMemberIdentity.class)))
                .thenReturn(ApiResponse.ok(profile("LEGACY_HKP_MEMBER_001", "15618789180")));

        Map<String, Object> gift = service.currentNewUserGift(user);

        assertThat(gift).isNull();
        verify(promotionClient, never()).currentNewUserGift(any(String.class));
    }

    private CrmMemberProfileView profile(String memberNo, String phone) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-30T10:20:00+08:00");
        return new CrmMemberProfileView(
                memberNo,
                "WECHAT",
                "wx-hkp-app",
                "hkp-openid-legacy-bind",
                "微信用户",
                "",
                phone,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "scheme_family",
                "亲子成长方案",
                "L1",
                "初级会员",
                1,
                "#FFC23D",
                null,
                0,
                null,
                null,
                null,
                0L,
                0,
                0,
                0L,
                "ENABLED",
                now,
                now
        );
    }
}
