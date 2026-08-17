package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.BenefitUpsertRequest;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberBenefitRow;
import com.example.hellokitty.adminconfig.service.AdminExportTaskDispatcher;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MemberAdminBenefitCacheTest {

    @Test
    void upsertBenefitEvictsMiniProgramBenefitCache() {
        MemberAdminMapper mapper = mock(MemberAdminMapper.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        MemberAdminRepository repository = new MemberAdminRepository(
                mapper,
                mock(AdminExportTaskDispatcher.class),
                mock(AdminExportFileStorage.class),
                new ObjectMapper(),
                redisTemplate
        );
        OffsetDateTime now = OffsetDateTime.parse("2026-08-17T15:48:09+08:00");
        MemberBenefitRow existing = new MemberBenefitRow(
                "BENEFIT_L1_BIRTHDAY",
                "L1",
                "[\"L1\"]",
                "BIRTHDAY",
                "生日礼遇",
                "园内商店免费得精美礼品 1 份；园内餐厅免费得精美礼品 1 份",
                null,
                "1份",
                0,
                null,
                "[]",
                "[]",
                null,
                null,
                null,
                null,
                0,
                0,
                null,
                "[]",
                "[]",
                "published",
                "[\"miniProgram\"]",
                null,
                null,
                "admin",
                now
        );
        when(mapper.findBenefitRowByNo("BENEFIT_L1_BIRTHDAY")).thenReturn(existing);
        when(mapper.upsertBenefit(
                any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), any(),
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()
        )).thenReturn(1);
        when(mapper.findMemberSchemes(isNull(), isNull(), anyInt(), anyInt())).thenReturn(List.of());
        when(mapper.findGrowthSchemeRows(isNull(), isNull(), isNull(), anyInt(), anyInt())).thenReturn(List.of());

        repository.upsertBenefit(new BenefitUpsertRequest(
                "BENEFIT_L1_BIRTHDAY",
                "L1",
                List.of("L1"),
                "birthday",
                "生日礼遇",
                "顽乐馆（园内）免费得精美礼品 1 份；甜品小屋（园内）免费得精美礼品 1 份",
                null,
                "1份",
                0,
                null,
                List.of(),
                List.of(),
                null,
                null,
                null,
                null,
                "published",
                List.of("miniProgram"),
                null,
                null,
                "admin"
        ));

        verify(redisTemplate).delete("hellokitty:crm:benefit:item:BENEFIT_L1_BIRTHDAY");
        verify(redisTemplate).delete("hellokitty:crm:benefit:list:ACTIVE:L1");
        verify(redisTemplate).delete("hellokitty:crm:benefit:list:ALL:L1");
    }
}
