package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileView;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberProfileRow;
import com.example.hellokitty.adminconfig.service.AdminExportTaskDispatcher;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Method;
import java.time.OffsetDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MemberAdminKcoinBalanceContractTest {

    @Test
    void profileReturnsSplitKcoinAndActivityBalances() {
        MemberAdminMapper mapper = mock(MemberAdminMapper.class);
        MemberAdminRepository repository = new MemberAdminRepository(
                mapper,
                mock(AdminExportTaskDispatcher.class),
                mock(AdminExportFileStorage.class),
                new ObjectMapper(),
                mock(org.springframework.data.redis.core.StringRedisTemplate.class)
        );
        String memberNo = "HKP_MEMBER_ASSET_001";
        when(mapper.findProfileRowByMemberNo(memberNo, null, null))
                .thenReturn(memberProfileRow(memberNo));

        ProfileView profile = repository.findProfile(memberNo);

        assertThat(profile.cardCoinBalanceCent()).isZero();
        assertThat(profile.activityBalanceCent()).isEqualTo(22_800L);
        assertThat(profile.cardBalanceCent()).isEqualTo(22_800L);
        assertThat(profile.cardAssets())
                .singleElement()
                .satisfies(asset -> {
                    assertThat(asset.cardCoinBalanceCent()).isZero();
                    assertThat(asset.activityBalanceCent()).isEqualTo(22_800L);
                    assertThat(asset.balanceCent()).isEqualTo(22_800L);
                });
        assertThat(profile.cardAssets()).singleElement().satisfies(card -> {
            assertThat(card.cardCoinBalanceCent()).isZero();
            assertThat(card.activityBalanceCent()).isEqualTo(22_800L);
            assertThat(card.balanceCent()).isEqualTo(22_800L);
        });

        String cardNo = "HKP_CARD_ASSET_001";
        when(mapper.findProfileRowForLookup(null, null, null, null, cardNo, null, null))
                .thenReturn(memberProfileRow(memberNo));

        Map<String, Object> cardDetail = repository.memberCard(cardNo);

        assertThat(cardDetail)
                .containsEntry("cardCoinBalanceCent", 0L)
                .containsEntry("activityBalanceCent", 22_800L)
                .containsEntry("balanceCent", 22_800L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void profileExportAndSnapshotKeepSplitBalanceSemantics() throws Exception {
        MemberAdminRepository repository = new MemberAdminRepository(
                mock(MemberAdminMapper.class),
                mock(AdminExportTaskDispatcher.class),
                mock(AdminExportFileStorage.class),
                new ObjectMapper(),
                mock(org.springframework.data.redis.core.StringRedisTemplate.class)
        );
        MemberProfileRow row = memberProfileRow("HKP_MEMBER_ASSET_002");
        Method exportMethod = MemberAdminRepository.class.getDeclaredMethod(
                "toProfileExportRow",
                MemberProfileRow.class,
                boolean.class
        );
        exportMethod.setAccessible(true);
        Method snapshotMethod = MemberAdminRepository.class.getDeclaredMethod(
                "profileSnapshot",
                MemberProfileRow.class
        );
        snapshotMethod.setAccessible(true);
        Method headerMethod = MemberAdminRepository.class.getDeclaredMethod(
                "memberExportHeaderLabel",
                String.class
        );
        headerMethod.setAccessible(true);

        Map<String, Object> exportRow = (Map<String, Object>) exportMethod.invoke(repository, row, true);
        Map<String, Object> snapshot = (Map<String, Object>) snapshotMethod.invoke(repository, row);

        assertThat(exportRow)
                .containsEntry("cardCoinBalanceCent", 0L)
                .containsEntry("activityBalanceCent", 22_800L)
                .containsEntry("cardBalanceCent", 22_800L);
        assertThat(snapshot)
                .containsEntry("cardCoinBalanceCent", 0L)
                .containsEntry("activityBalanceCent", 22_800L)
                .containsEntry("cardBalanceCent", 22_800L);
        assertThat(headerMethod.invoke(repository, "cardCoinBalanceCent")).isEqualTo("K币/卡币余额(分)");
        assertThat(headerMethod.invoke(repository, "activityBalanceCent")).isEqualTo("活动币余额(分)");
        assertThat(headerMethod.invoke(repository, "cardBalanceCent")).isEqualTo("账户总额(分)");
    }

    private MemberProfileRow memberProfileRow(String memberNo) {
        OffsetDateTime now = OffsetDateTime.parse("2026-07-14T21:00:00+08:00");
        return new MemberProfileRow(
                memberNo,
                "WECHAT",
                null,
                null,
                "member",
                "测试会员",
                null,
                "86",
                "13800138000",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "import",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "L1",
                "初级会员",
                1,
                null,
                null,
                0L,
                null,
                null,
                null,
                0L,
                null,
                null,
                null,
                0,
                0,
                null,
                null,
                0L,
                22_800L,
                22_800L,
                0L,
                22_800L,
                0L,
                0L,
                null,
                null,
                null,
                false,
                true,
                memberNo,
                "active",
                null,
                null,
                now,
                null,
                0,
                0,
                0,
                now,
                now
        );
    }
}
