package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.auth.AdminConsoleLoginAccount;
import com.example.hellokitty.adminconfig.auth.VerifierLoginRequest;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountPermissionView;
import com.example.hellokitty.adminconfig.repository.AdminAccessRepository;
import com.example.hellokitty.adminconfig.security.AdminConsoleJwtTokenService;
import com.example.hellokitty.adminconfig.security.AdminConsoleSecurityProperties;
import com.example.hellokitty.adminconfig.security.AdminConsoleTokenStore;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminConsoleAuthServiceVerifierTest {

    private final AdminAccessRepository repository = mock(AdminAccessRepository.class);

    private final AdminConsoleAuthService service = new AdminConsoleAuthService(
            repository,
            mock(AdminConsoleJwtTokenService.class),
            mock(AdminConsoleTokenStore.class),
            new AdminConsoleSecurityProperties(),
            mock(AdminConsoleCaptchaService.class),
            mock(AdminGovernanceService.class)
    );

    @Test
    void verifierLoginRequiresVerifierOperatorRole() {
        AdminConsoleLoginAccount account = new AdminConsoleLoginAccount(
                "ACC-1",
                "operator",
                "核销员",
                passwordHash("correct-password"),
                "ENABLED",
                false
        );
        when(repository.findLoginAccountByUsername("operator")).thenReturn(Optional.of(account));
        when(repository.findAccountPermissions("ACC-1")).thenReturn(new AdminAccessAccountPermissionView(
                null,
                List.of(),
                List.of()
        ));

        assertThatThrownBy(() -> service.loginVerifier(
                new VerifierLoginRequest("operator", "correct-password")
        ))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AUTH_VERIFIER_ROLE_REQUIRED");
    }

    private String passwordHash(String password) {
        try {
            int iterations = 10_000;
            byte[] salt = "verifier-test-salt".getBytes(StandardCharsets.UTF_8);
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, 256);
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();
            return "PBKDF2WithHmacSHA256$"
                    + iterations
                    + "$"
                    + Base64.getUrlEncoder().withoutPadding().encodeToString(salt)
                    + "$"
                    + Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
