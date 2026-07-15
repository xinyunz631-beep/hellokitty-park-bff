package com.example.hellokitty.order.runtime.verifier;

import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;

/**
 * 核销应用运行时账号认证服务。
 */
@Service
public class VerifierAuthService {

    private static final String VERIFIER_ROLE_CODE = "VERIFIER_OPERATOR";

    private final VerifierAuthRepository repository;

    public VerifierAuthService(VerifierAuthRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public VerifierSessionView login(VerifierLoginRequest request) {
        VerifierLoginAccount account = repository.findLoginAccount(request.username())
                .orElseThrow(this::loginFailed);
        if (!"ENABLED".equals(account.status())) {
            throw new BizException("ADMIN_AUTH_ACCOUNT_DISABLED", "控制台账号已禁用");
        }
        if (!matchesPassword(request.password(), account.passwordHash())) {
            throw loginFailed();
        }

        List<VerifierSessionRoleView> roles = repository.findEnabledRoles(account.accountNo());
        boolean verifierOperator = roles.stream()
                .anyMatch(role -> VERIFIER_ROLE_CODE.equals(role.roleCode()));
        if (!verifierOperator) {
            throw new BizException("ADMIN_AUTH_VERIFIER_ROLE_REQUIRED", "当前账号未分配核销操作员角色");
        }

        repository.touchLastLogin(account.accountNo());
        return new VerifierSessionView(
                new VerifierAccountView(
                        account.accountNo(),
                        account.username(),
                        account.displayName(),
                        account.status()
                ),
                roles,
                repository.findEnabledPermissions(account.accountNo())
        );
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
