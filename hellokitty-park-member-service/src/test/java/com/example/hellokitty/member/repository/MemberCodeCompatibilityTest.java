package com.example.hellokitty.member.repository;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MemberCodeCompatibilityTest {

    private static final String SHORT_TOKEN = "H:7K3M9P2X5Q";

    private static final String DASHED_TOKEN =
            "MEMBER_CODE_TOKEN:16135502-fae5-33e0-8a32-5cc826b61234";

    private static final String COMPACT_TOKEN =
            "MEMBER_CODE_TOKEN:16135502fae533e08a325cc826b61234";

    @Test
    void issuedAliasesShouldNormalizeShortTokenWithoutAddingLongAlias() {
        assertThat(MemberCodeCompatibility.issuedAliases(SHORT_TOKEN.toLowerCase()))
                .containsExactly(SHORT_TOKEN);
        assertThat(SHORT_TOKEN).hasSize(12);
    }

    @Test
    void shortTokenShouldPadToFixedTwelveCharacterLength() {
        assertThat(MemberCodeCompatibility.shortToken(new UUID(0L, 0L)))
                .isEqualTo("H:0000000000");
    }

    @Test
    void compactTokenShouldRemainCompatibleDuringRollingRelease() {
        List<String> aliases = MemberCodeCompatibility.issuedAliases(COMPACT_TOKEN);

        assertThat(aliases).containsExactly(
                COMPACT_TOKEN,
                "MEMBER_CODE_TOKEN:16135502FAE533E08A325CC826B61234"
        );
        assertThat(aliases.get(0)).hasSize(50);
        assertThat(aliases.get(1)).hasSize(50);
    }

    @Test
    void dashedTokenShouldRemainCompatibleDuringRollingRelease() {
        assertThat(MemberCodeCompatibility.issuedAliases(DASHED_TOKEN)).containsExactly(
                DASHED_TOKEN,
                "MEMBER_CODE_TOKEN:16135502-FAE5-33E0-8A32-5CC826B6"
        );
    }

    @Test
    void lookupCandidatesShouldCanonicalizeLowercaseShortToken() {
        assertThat(MemberCodeCompatibility.lookupCandidates(SHORT_TOKEN.toLowerCase()))
                .contains(SHORT_TOKEN);
    }

    @Test
    void lookupCandidatesShouldCanonicalizeUppercaseCompactToken() {
        assertThat(MemberCodeCompatibility.lookupCandidates(COMPACT_TOKEN.toUpperCase()))
                .contains(COMPACT_TOKEN);
    }

    @Test
    void lookupCandidatesShouldCanonicalizeUppercaseDashedToken() {
        assertThat(MemberCodeCompatibility.lookupCandidates(DASHED_TOKEN.toUpperCase()))
                .contains(DASHED_TOKEN);
    }

    @Test
    void lookupCandidatesShouldCanonicalizeLowercaseLegacyPosToken() {
        String legacyToken = MemberCodeCompatibility.legacyPosAlias(DASHED_TOKEN).toLowerCase();

        assertThat(MemberCodeCompatibility.lookupCandidates(legacyToken))
                .contains(MemberCodeCompatibility.legacyPosAlias(DASHED_TOKEN));
    }

    @Test
    void dynamicTokenPrefixShouldBeCaseInsensitive() {
        assertThat(MemberCodeCompatibility.isDynamicToken(SHORT_TOKEN.toLowerCase())).isTrue();
        assertThat(MemberCodeCompatibility.isDynamicToken(COMPACT_TOKEN.toLowerCase())).isTrue();
        assertThat(MemberCodeCompatibility.isDynamicToken("MBR_10001")).isFalse();
        assertThat(MemberCodeCompatibility.isDynamicToken("36B353187139")).isFalse();
    }
}
