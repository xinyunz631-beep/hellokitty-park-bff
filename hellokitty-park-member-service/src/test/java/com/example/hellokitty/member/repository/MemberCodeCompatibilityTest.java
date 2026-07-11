package com.example.hellokitty.member.repository;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MemberCodeCompatibilityTest {

    private static final String CANONICAL_TOKEN =
            "MEMBER_CODE_TOKEN:16135502-fae5-33e0-8a32-5cc826b61234";

    @Test
    void issuedAliasesShouldIncludeCanonicalAndLegacyPosToken() {
        List<String> aliases = MemberCodeCompatibility.issuedAliases(CANONICAL_TOKEN);

        assertThat(aliases).containsExactly(
                CANONICAL_TOKEN,
                "MEMBER_CODE_TOKEN:16135502-FAE5-33E0-8A32-5CC826B6"
        );
        assertThat(aliases.get(1)).hasSize(50);
    }

    @Test
    void lookupCandidatesShouldCanonicalizeUppercaseFullToken() {
        assertThat(MemberCodeCompatibility.lookupCandidates(CANONICAL_TOKEN.toUpperCase()))
                .contains(CANONICAL_TOKEN);
    }

    @Test
    void lookupCandidatesShouldCanonicalizeLowercaseLegacyPosToken() {
        String legacyToken = MemberCodeCompatibility.legacyPosAlias(CANONICAL_TOKEN).toLowerCase();

        assertThat(MemberCodeCompatibility.lookupCandidates(legacyToken))
                .contains(MemberCodeCompatibility.legacyPosAlias(CANONICAL_TOKEN));
    }

    @Test
    void dynamicTokenPrefixShouldBeCaseInsensitive() {
        assertThat(MemberCodeCompatibility.isDynamicToken(CANONICAL_TOKEN.toLowerCase())).isTrue();
        assertThat(MemberCodeCompatibility.isDynamicToken("MBR_10001")).isFalse();
    }
}
