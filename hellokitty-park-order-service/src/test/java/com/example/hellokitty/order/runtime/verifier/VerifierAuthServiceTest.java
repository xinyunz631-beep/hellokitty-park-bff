package com.example.hellokitty.order.runtime.verifier;

import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VerifierAuthServiceTest {

    private final VerifierAuthRepository repository = mock(VerifierAuthRepository.class);

    private final VerifierAuthService service = new VerifierAuthService(repository);

    @Test
    void loginShouldReturnVerifierSessionForEnabledOperator() {
        VerifierLoginAccount account = account();
        when(repository.findLoginAccount("operator")).thenReturn(Optional.of(account));
        when(repository.findEnabledRoles("ACC-1"))
                .thenReturn(List.of(new VerifierSessionRoleView("VERIFIER_OPERATOR", "核销操作员")));
        when(repository.findEnabledPermissions("ACC-1"))
                .thenReturn(List.of(new VerifierPermissionView("API_ADMIN_COUPON_VERIFY", "券码核销")));

        VerifierSessionView result = service.login(new VerifierLoginRequest("operator", "correct-password"));

        assertThat(result.account().accountNo()).isEqualTo("ACC-1");
        assertThat(result.roles()).extracting(VerifierSessionRoleView::roleCode)
                .containsExactly("VERIFIER_OPERATOR");
        verify(repository).touchLastLogin("ACC-1");
    }

    @Test
    void loginShouldRequireVerifierOperatorRole() {
        when(repository.findLoginAccount("operator")).thenReturn(Optional.of(account()));
        when(repository.findEnabledRoles("ACC-1")).thenReturn(List.of());

        assertThatThrownBy(() -> service.login(new VerifierLoginRequest("operator", "correct-password")))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AUTH_VERIFIER_ROLE_REQUIRED");
    }

    @Test
    void loginShouldRejectWrongPassword() {
        when(repository.findLoginAccount("operator")).thenReturn(Optional.of(account()));

        assertThatThrownBy(() -> service.login(new VerifierLoginRequest("operator", "wrong-password")))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AUTH_LOGIN_FAILED");
    }

    private VerifierLoginAccount account() {
        return new VerifierLoginAccount(
                "ACC-1",
                "operator",
                "核销员",
                passwordHash("correct-password"),
                "ENABLED"
        );
    }

    private String passwordHash(String password) {
        try {
            int iterations = 10_000;
            byte[] salt = "hkp-verifier-salt".getBytes(StandardCharsets.UTF_8);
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
