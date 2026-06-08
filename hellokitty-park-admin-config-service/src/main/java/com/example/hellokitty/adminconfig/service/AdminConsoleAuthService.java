package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.auth.AdminConsoleLoginAccount;
import com.example.hellokitty.adminconfig.auth.AdminConsoleLoginRequest;
import com.example.hellokitty.adminconfig.auth.AdminConsoleLogoutRequest;
import com.example.hellokitty.adminconfig.auth.AdminConsolePasswordChangeRequest;
import com.example.hellokitty.adminconfig.auth.AdminConsoleProfileUpdateRequest;
import com.example.hellokitty.adminconfig.auth.AdminConsoleRefreshRequest;
import com.example.hellokitty.adminconfig.auth.AdminConsoleTokenResponse;
import com.example.hellokitty.adminconfig.auth.VerifierLoginRequest;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountPermissionView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountView;
import com.example.hellokitty.adminconfig.repository.AdminAccessRepository;
import com.example.hellokitty.adminconfig.security.AdminConsoleIssuedAccessToken;
import com.example.hellokitty.adminconfig.security.AdminConsoleJwtTokenService;
import com.example.hellokitty.adminconfig.security.AdminConsoleRefreshTokenSession;
import com.example.hellokitty.adminconfig.security.AdminConsoleSecurityProperties;
import com.example.hellokitty.adminconfig.security.AdminConsoleTokenStore;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.error.BizException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

/**
 * 管理后台登录、刷新令牌和登出逻辑。
 */
@Service
public class AdminConsoleAuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private static final String VERIFIER_ROLE_CODE = "VERIFIER_OPERATOR";

    private final AdminAccessRepository adminAccessRepository;

    private final AdminConsoleJwtTokenService jwtTokenService;

    private final AdminConsoleTokenStore tokenStore;

    private final AdminConsoleSecurityProperties properties;

    private final AdminConsoleCaptchaService captchaService;

    private final AdminGovernanceService adminGovernanceService;

    public AdminConsoleAuthService(
            AdminAccessRepository adminAccessRepository,
            AdminConsoleJwtTokenService jwtTokenService,
            AdminConsoleTokenStore tokenStore,
            AdminConsoleSecurityProperties properties,
            AdminConsoleCaptchaService captchaService,
            AdminGovernanceService adminGovernanceService
    ) {
        this.adminAccessRepository = adminAccessRepository;
        this.jwtTokenService = jwtTokenService;
        this.tokenStore = tokenStore;
        this.properties = properties;
        this.captchaService = captchaService;
        this.adminGovernanceService = adminGovernanceService;
    }

    @Transactional
    public AdminConsoleTokenResponse login(AdminConsoleLoginRequest request, HttpServletRequest servletRequest) {
        try {
            captchaService.verify(request.captchaKey(), request.captchaCode());
            AdminConsoleLoginAccount account = authenticateAccount(request.username(), request.password());
            adminAccessRepository.touchLastLogin(account.accountNo());
            AdminConsoleTokenResponse response = issueTokenPair(account);
            adminGovernanceService.recordLogin(
                    request.username(),
                    account.accountNo(),
                    account.displayName(),
                    true,
                    null,
                    null,
                    servletRequest
            );
            return response;
        } catch (BizException exception) {
            adminGovernanceService.recordLogin(
                    request.username(),
                    null,
                    null,
                    false,
                    exception.code(),
                    exception.getMessage(),
                    servletRequest
            );
            throw exception;
        }
    }

    @Transactional
    public AdminConsoleTokenResponse loginVerifier(VerifierLoginRequest request) {
        AdminConsoleLoginAccount account = authenticateAccount(request.username(), request.password());
        boolean verifierOperator = adminAccessRepository.findAccountPermissions(account.accountNo())
                .roles()
                .stream()
                .anyMatch(role -> VERIFIER_ROLE_CODE.equals(role.roleCode())
                        && "ENABLED".equals(role.status()));
        if (!verifierOperator) {
            throw new BizException("ADMIN_AUTH_VERIFIER_ROLE_REQUIRED", "当前账号未分配核销操作员角色");
        }
        adminAccessRepository.touchLastLogin(account.accountNo());
        return issueTokenPair(account);
    }

    private AdminConsoleTokenResponse authenticate(String username, String password) {
        AdminConsoleLoginAccount account = authenticateAccount(username, password);
        adminAccessRepository.touchLastLogin(account.accountNo());
        return issueTokenPair(account);
    }

    private AdminConsoleLoginAccount authenticateAccount(String username, String password) {
        AdminConsoleLoginAccount account = adminAccessRepository.findLoginAccountByUsername(username)
                .orElseThrow(() -> loginFailed());
        assertAccountEnabled(account);
        if (!matchesPassword(password, account.passwordHash())) {
            throw loginFailed();
        }
        return account;
    }

    public AdminConsoleTokenResponse refresh(AdminConsoleRefreshRequest request) {
        AdminConsoleRefreshTokenSession session = tokenStore.findRefreshToken(request.refreshToken())
                .orElseThrow(() -> new BizException("ADMIN_AUTH_REFRESH_TOKEN_INVALID", "控制台刷新令牌无效或已过期"));
        if (!session.expiresAt().isAfter(Instant.now())) {
            tokenStore.deleteRefreshToken(request.refreshToken());
            throw new BizException("ADMIN_AUTH_REFRESH_TOKEN_EXPIRED", "控制台刷新令牌已过期");
        }

        AdminConsoleLoginAccount account = adminAccessRepository.findLoginAccountByAccountNo(session.accountNo())
                .orElseThrow(() -> new BizException("ADMIN_AUTH_ACCOUNT_NOT_FOUND", "控制台账号不存在"));
        assertAccountEnabled(account);

        tokenStore.deleteRefreshToken(request.refreshToken());
        return issueTokenPair(account);
    }

    public void logout(AdminConsoleUser user, AdminConsoleLogoutRequest request) {
        if (request != null && StringUtils.hasText(request.refreshToken())) {
            tokenStore.deleteRefreshToken(request.refreshToken());
        }
        tokenStore.blacklist(user.tokenId(), Duration.between(Instant.now(), user.expiresAt()));
    }

    public AdminAccessAccountPermissionView me(AdminConsoleUser user) {
        return adminAccessRepository.findAccountPermissions(user.accountNo());
    }

    @Transactional
    public void changePassword(AdminConsoleUser user, AdminConsolePasswordChangeRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new BizException("ADMIN_AUTH_PASSWORD_CONFIRM_MISMATCH", "两次输入的新密码不一致");
        }
        AdminConsoleLoginAccount account = adminAccessRepository.findLoginAccountByAccountNo(user.accountNo())
                .orElseThrow(() -> new BizException("ADMIN_AUTH_ACCOUNT_NOT_FOUND", "控制台账号不存在"));
        assertAccountEnabled(account);
        if (!matchesPassword(request.currentPassword(), account.passwordHash())) {
            throw new BizException("ADMIN_AUTH_CURRENT_PASSWORD_INVALID", "当前密码不正确");
        }
        adminAccessRepository.resetPassword(account.accountNo(), request.newPassword(), user.username());
    }

    @Transactional
    public AdminAccessAccountView updateProfile(AdminConsoleUser user, AdminConsoleProfileUpdateRequest request) {
        return adminAccessRepository.updateProfile(
                user.accountNo(),
                request.displayName(),
                request.phone(),
                request.email(),
                user.username()
        );
    }

    private AdminConsoleTokenResponse issueTokenPair(AdminConsoleLoginAccount account) {
        AdminConsoleIssuedAccessToken accessToken = jwtTokenService.issue(account.accountNo(), account.username());
        String refreshToken = jwtTokenService.randomBase64Url(48);
        AdminConsoleRefreshTokenSession session = new AdminConsoleRefreshTokenSession(
                account.accountNo(),
                account.username(),
                Instant.now().plus(properties.getJwt().getRefreshTokenTtl())
        );
        tokenStore.saveRefreshToken(refreshToken, session, properties.getJwt().getRefreshTokenTtl());
        return new AdminConsoleTokenResponse(
                TOKEN_TYPE,
                accessToken.token(),
                properties.getJwt().getAccessTokenTtl().toSeconds(),
                refreshToken,
                properties.getJwt().getRefreshTokenTtl().toSeconds(),
                adminAccessRepository.findAccountPermissions(account.accountNo())
        );
    }

    private void assertAccountEnabled(AdminConsoleLoginAccount account) {
        if (!"ENABLED".equals(account.status())) {
            throw new BizException("ADMIN_AUTH_ACCOUNT_DISABLED", "控制台账号已禁用");
        }
    }

    private boolean matchesPassword(String rawPassword, String storedHash) {
        if (!StringUtils.hasText(rawPassword) || !StringUtils.hasText(storedHash)) {
            return false;
        }
        String[] parts = storedHash.split("\\$");
        if (parts.length != 4 || !"PBKDF2WithHmacSHA256".equals(parts[0])) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getUrlDecoder().decode(parts[2]);
            byte[] expectedHash = Base64.getUrlDecoder().decode(parts[3]);
            PBEKeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt, iterations, expectedHash.length * 8);
            byte[] actualHash = SecretKeyFactory.getInstance(parts[0]).generateSecret(spec).getEncoded();
            return MessageDigest.isEqual(expectedHash, actualHash);
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            return false;
        }
    }

    private BizException loginFailed() {
        return new BizException("ADMIN_AUTH_LOGIN_FAILED", "控制台用户名或密码错误");
    }
}
