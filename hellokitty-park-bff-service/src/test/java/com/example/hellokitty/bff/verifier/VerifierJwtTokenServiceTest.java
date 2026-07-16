package com.example.hellokitty.bff.verifier;

import com.example.hellokitty.bff.security.AuthenticatedVerifier;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class VerifierJwtTokenServiceTest {

    @Test
    void issueShouldCreateTokenThatCanBeParsedByBff() {
        VerifierAuthProperties properties = new VerifierAuthProperties();
        properties.getJwt().setIssuer("hellokitty-park-bff-service");
        properties.getJwt().setSecret("hkp-verifier-test-secret");
        properties.getJwt().setAccessTokenTtl(Duration.ofMinutes(30));
        VerifierJwtTokenService service = new VerifierJwtTokenService(
                properties,
                JsonMapper.builder().findAndAddModules().build()
        );
        BffVerifierSessionView session = new BffVerifierSessionView(
                new BffVerifierAccountView("ACC-1", "operator", "核销员", "ENABLED"),
                List.of(),
                List.of()
        );

        BffVerifierTokenResponse response = service.issue(session);
        AuthenticatedVerifier verifier = service.parse(response.accessToken());

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(1800);
        assertThat(verifier.accountNo()).isEqualTo("ACC-1");
        assertThat(verifier.username()).isEqualTo("operator");
    }
}
