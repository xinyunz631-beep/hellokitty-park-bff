package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.EntryItemView;
import com.example.hellokitty.adminconfig.dto.member.MemberAdminRecords.ProfileCreateRequest;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberBenefitRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberExportTaskRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberGrowthRecordRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberGrowthSchemeRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberLevelRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberProfileCouponHoldingRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberProfileCouponPackageRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberProfileRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberSchemeRow;
import com.example.hellokitty.adminconfig.mapper.MemberAdminMapper.MemberTransactionRow;
import com.example.hellokitty.adminconfig.service.AdminExportTaskDispatcher;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MemberAdminRepositoryTest {

    private final MemberAdminMapper mapper = mock(MemberAdminMapper.class);

    private final AdminExportTaskDispatcher exportTaskDispatcher = mock(AdminExportTaskDispatcher.class);

    private final AdminExportFileStorage exportFileStorage = mock(AdminExportFileStorage.class);

    private final org.springframework.data.redis.core.StringRedisTemplate redisTemplate = mock(org.springframework.data.redis.core.StringRedisTemplate.class);

    private final MemberAdminRepository repository = new MemberAdminRepository(
            mapper,
            exportTaskDispatcher,
            exportFileStorage,
            new ObjectMapper(),
            redisTemplate
    );

    @Test
    void createProfileExportPersistsQueuedTask() {
        when(mapper.findProfileExportTaskByIdentity(anyString()))
                .thenAnswer(invocation -> exportTaskRow(invocation.getArgument(0), "finished", "/api/admin-config/members/exports/download"));

        Map<String, Object> response = repository.createProfileExport(Map.of(
                "exportFormat", "XLSX",
                "filters", Map.ofEntries(
                        Map.entry("keyword", "顾悠悠"),
                        Map.entry("status", "active"),
                        Map.entry("levelCode", "L2"),
                        Map.entry("memberType", "member"),
                        Map.entry("memberSchemeId", "SCHEME-A"),
                        Map.entry("sourceChannel", "offlineManual"),
                        Map.entry("legacyBound", true),
                        Map.entry("riskFlag", "blacklist"),
                        Map.entry("registeredStartAt", "2026-06-01 00:00"),
                        Map.entry("registeredEndAt", "2026-06-30 23:59"),
                        Map.entry("lastPaidStartAt", "2026-06-10 00:00"),
                        Map.entry("lastPaidEndAt", "2026-06-20 23:59"),
                        Map.entry("joinStoreId", "STORE-001"),
                        Map.entry("hasPhone", true),
                        Map.entry("hasPurchasedTicket", true),
                        Map.entry("hasPurchasedFastPass", false),
                        Map.entry("hasPurchasedAnnualCard", true),
                        Map.entry("purchaseStartAt", "2026-06-01 00:00"),
                        Map.entry("purchaseEndAt", "2026-06-30 23:59"),
                        Map.entry("startAt", "2026-06-12 09:00"),
                        Map.entry("endAt", "2026-06-12 10:00")
                ),
                "columns", List.of("memberNo", "nickName", "phone"),
                "operator", "客服A"
        ));

        ArgumentCaptor<String> taskIdCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> taskNameCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> filtersCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> columnsCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertProfileExportTask(
                taskIdCaptor.capture(),
                taskNameCaptor.capture(),
                eq("profiles"),
                eq("xlsx"),
                eq("queued"),
                anyLong(),
                any(OffsetDateTime.class),
                any(OffsetDateTime.class),
                eq("客服A"),
                isNull(),
                isNull(),
                filtersCaptor.capture(),
                columnsCaptor.capture(),
                any(OffsetDateTime.class)
        );
        verify(mapper).findProfileExportTaskByIdentity(taskIdCaptor.getValue());
        assertThat(taskIdCaptor.getValue()).startsWith("MEM-");
        assertThat(taskNameCaptor.getValue()).startsWith("会员档案导出-");
        assertThat(filtersCaptor.getValue()).contains("\"keyword\":\"顾悠悠\"");
        assertThat(filtersCaptor.getValue()).contains("\"status\":\"active\"");
        assertThat(filtersCaptor.getValue()).contains("\"levelCode\":\"L2\"");
        assertThat(filtersCaptor.getValue()).contains("\"memberSchemeId\":\"SCHEME-A\"");
        assertThat(filtersCaptor.getValue()).contains("\"registeredStartAt\":\"2026-06-01 00:00:00\"");
        assertThat(filtersCaptor.getValue()).contains("\"lastPaidStartAt\":\"2026-06-10 00:00:00\"");
        assertThat(filtersCaptor.getValue()).contains("\"joinStoreId\":\"STORE-001\"");
        assertThat(filtersCaptor.getValue()).contains("\"hasPhone\":true");
        assertThat(filtersCaptor.getValue()).contains("\"hasPurchasedTicket\":true");
        assertThat(filtersCaptor.getValue()).contains("\"hasPurchasedFastPass\":false");
        assertThat(filtersCaptor.getValue()).contains("\"hasPurchasedAnnualCard\":true");
        assertThat(filtersCaptor.getValue()).contains("\"purchaseStartAt\":\"2026-06-01 00:00:00\"");
        assertThat(columnsCaptor.getValue()).contains("memberNo", "nickName", "phone");
        assertThat(response.get("taskId")).isEqualTo(taskIdCaptor.getValue());
        assertThat(response.get("status")).isEqualTo("finished");
        assertThat(response.get("downloadUrl")).isEqualTo("/api/admin-config/members/exports/download");
    }

    @Test
    void downloadProfileExportTaskRejectsNotReadyFile() {
        when(mapper.findProfileExportTaskByIdentity("MEM-1")).thenReturn(exportTaskRow("MEM-1", "queued", null));

        assertThatThrownBy(() -> repository.downloadProfileExportTask("MEM-1"))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_MEMBER_EXPORT_TASK_FILE_NOT_READY");
    }

    @Test
    void profileExportTasksUsesProcessedCountForProcessingProgress() {
        when(mapper.countProfileExportTasks(isNull(), isNull(), eq("processing"), isNull(), isNull())).thenReturn(1L);
        when(mapper.findProfileExportTasks(
                isNull(),
                isNull(),
                eq("processing"),
                isNull(),
                isNull(),
                eq(10),
                eq(0)
        )).thenReturn(List.of(exportTaskRow(
                "MEM-20260627063225-F0FE3F90",
                "processing",
                null,
                315_000L,
                490_133L
        )));

        PageResult<Map<String, Object>> page = repository.profileExportTasks(null, "processing", null, null, 1, 10);

        Map<String, Object> item = page.list().getFirst();
        assertThat(item.get("processedCount")).isEqualTo(315_000L);
        assertThat(item.get("progress")).isEqualTo(64);
        assertThat(item.get("progressPercent")).isEqualTo(64);
    }

    @Test
    void findProfilesShouldExposeBackendDisplayLabelsForMemberEnums() {
        when(mapper.countProfiles(
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull()
        )).thenReturn(1L);
        when(mapper.findProfileRows(
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(20),
                eq(0)
        )).thenReturn(List.of(memberProfileRow(
                "MBR-HKP-TAG",
                "86",
                "13800138000",
                "legacyImport",
                "[\"legacyImport\",\"CRM会员\"]",
                "ENABLED"
        )));

        var page = repository.findProfiles(
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                1,
                20
        );

        assertThat(page.total()).isEqualTo(1L);
        assertThat(page.list()).singleElement().satisfies(profile -> {
            assertThat(profile.memberTypeDisplay()).isEqualTo("会员");
            assertThat(profile.platformDisplay()).isEqualTo("微信");
            assertThat(profile.sourceChannelDisplay()).isEqualTo("老会员导入");
            assertThat(profile.statusDisplay()).isEqualTo("正常");
            assertThat(profile.memberTags()).containsExactly("老会员导入", "CRM会员");
        });
    }

    @Test
    void createProfileExportStreamsCsvRowsByBatch() throws Exception {
        doAnswer(invocation -> {
            invocation.<Runnable>getArgument(1).run();
            return null;
        }).when(exportTaskDispatcher).dispatchAfterCommit(anyString(), any(Runnable.class));
        when(mapper.countProfiles(
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any()
        )).thenReturn(2L);
        when(mapper.findProfileRows(
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(5_000),
                eq(0)
        )).thenReturn(List.of(memberProfileRow("MBR-1", "86", "13800138001")));
        when(mapper.findProfileRows(
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(5_000),
                eq(5_000)
        )).thenReturn(List.of(memberProfileRow("MBR-2", "86", "13800138002")));
        when(mapper.findProfileRows(
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(5_000),
                eq(10_000)
        )).thenReturn(List.of());
        when(mapper.findProfileExportTaskByIdentity(anyString()))
                .thenAnswer(invocation -> exportTaskRow(invocation.getArgument(0), "finished", "/ng/export.csv"));
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        doAnswer(invocation -> {
            AdminExportFileStorage.StreamingWriter writer = invocation.getArgument(3);
            writer.write(written);
            return new AdminExportFileStorage.StoredExport(
                    "exports/member-exports/test.csv",
                    "/tmp/test.csv",
                    "/ng/export.csv",
                    written.size()
            );
        }).when(exportFileStorage).writeStreaming(eq("member-exports"), anyString(), eq("csv"), any());

        repository.createProfileExport(Map.of("exportFormat", "csv"));

        verify(exportFileStorage).writeStreaming(eq("member-exports"), anyString(), eq("csv"), any());
        verify(exportFileStorage, never()).write(eq("member-exports"), anyString(), anyString(), any(byte[].class));
        verify(mapper).updateProfileExportTaskProgress(
                anyString(),
                eq(1L),
                eq("system"),
                any(OffsetDateTime.class)
        );
        verify(mapper).updateProfileExportTaskProgress(
                anyString(),
                eq(2L),
                eq("system"),
                any(OffsetDateTime.class)
        );
        verify(mapper).completeProfileExportTask(
                anyString(),
                eq("finished"),
                eq(2L),
                eq("/ng/export.csv"),
                eq("/tmp/test.csv"),
                anyLong(),
                isNull(),
                eq("system"),
                any(OffsetDateTime.class),
                any(OffsetDateTime.class)
        );
        String csv = written.toString(StandardCharsets.UTF_8);
        assertThat(csv)
                .contains("memberNo,memberName")
                .contains("MBR-1")
                .contains("MBR-2");
    }

    @Test
    void uploadImportPersistsUploadedTask() {
        Map<String, Object> response = repository.uploadImport(Map.of(
                "fileName", "members.xlsx",
                "fileUrl", "https://example.test/members.xlsx",
                "columns", List.of("memberNo", "phone"),
                "operator", "导入员A"
        ));

        ArgumentCaptor<String> taskIdCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> columnsCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertImportTask(
                taskIdCaptor.capture(),
                eq("members.xlsx"),
                eq("https://example.test/members.xlsx"),
                eq("uploaded"),
                columnsCaptor.capture(),
                any(String.class),
                eq("导入员A"),
                any(OffsetDateTime.class)
        );
        verify(mapper).findImportTaskByIdentity(taskIdCaptor.getValue());
        assertThat(taskIdCaptor.getValue()).startsWith("MIMP-");
        assertThat(columnsCaptor.getValue()).contains("memberNo", "phone");
        assertThat(response.get("taskId")).isEqualTo(taskIdCaptor.getValue());
        assertThat(response.get("status")).isEqualTo("uploaded");
    }

    @Test
    void upsertSchemePersistsPolicySnapshots() {
        when(mapper.findMemberSchemeByIdentity("scheme_family"))
                .thenReturn(memberSchemeRow("scheme_family", "亲子成长方案"));
        when(mapper.upsertMemberScheme(
                eq("scheme_family"),
                eq("亲子成长方案"),
                eq("enabled"),
                any(OffsetDateTime.class),
                isNull(),
                any(String.class),
                any(String.class),
                eq("retain"),
                eq("autoIssue"),
                eq("运营A"),
                any(OffsetDateTime.class)
        )).thenReturn(1);

        Map<String, Object> response = repository.upsertScheme(null, Map.of(
                "schemeId", "scheme_family",
                "schemeName", "亲子成长方案",
                "schemeStatus", "enabled",
                "effectiveAt", "2026-06-12 09:00",
                "growthPolicy", Map.of("linkedGrowthSchemeId", "growth_default_trade"),
                "pointsPolicy", Map.of("pointsExpireMode", "calendarYear"),
                "downgradePolicy", "retain",
                "benefitGrantPolicy", "autoIssue",
                "operatorName", "运营A"
        ));

        verify(mapper).upsertMemberScheme(
                eq("scheme_family"),
                eq("亲子成长方案"),
                eq("enabled"),
                any(OffsetDateTime.class),
                isNull(),
                any(String.class),
                any(String.class),
                eq("retain"),
                eq("autoIssue"),
                eq("运营A"),
                any(OffsetDateTime.class)
        );
        assertThat(response.get("schemeId")).isEqualTo("scheme_family");
        assertThat(response.get("schemeName")).isEqualTo("亲子成长方案");
    }

    @Test
    void lookupProfileShouldPassPhoneCountryCodeToMapper() {
        repository.lookupProfile(null, null, "+852", "13800138000", null);

        verify(mapper).findProfileRowForLookup(null, null, "852", "13800138000", null, null, null);
    }

    @Test
    void createProfileDuplicateCheckShouldRespectPhoneCountryCode() {
        when(mapper.findProfileRowForLookup(null, "MEM-EXIST", "852", "13800138000", null, null, null))
                .thenReturn(memberProfileRow("MBR-852", "852", "13800138000"));

        assertThatThrownBy(() -> repository.createProfile(new ProfileCreateRequest(
                "MEM-EXIST",
                null,
                "+852",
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
                null,
                false,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        )))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_MEMBER_PROFILE_DUPLICATED");

        verify(mapper).findProfileRowForLookup(null, "MEM-EXIST", "852", "13800138000", null, null, null);
    }

    @Test
    void findProfileShouldExposeDisplayAliasesForDetailSubtables() {
        when(mapper.findProfileRowByMemberNo("MBR-1", null, null)).thenReturn(memberProfileRow("MBR-1", "86", "13800138000"));
        when(mapper.findProfileCouponHoldingRows("MBR-1", 200, 0)).thenReturn(List.of(new MemberProfileCouponHoldingRow(
                "CI-1",
                "CCR-1",
                "CPN-1",
                null,
                "TPL-1",
                "满减券",
                "available",
                "¥30",
                "满100可用",
                "长期有效",
                OffsetDateTime.parse("2026-06-20T10:00:00+08:00"),
                null,
                null,
                "BATCH-1",
                "批次1",
                "batch",
                "商城活动",
                "园区门店",
                "运营A",
                "mallOrder",
                "ORD-COUPON-1"
        )));
        when(mapper.findMemberTransactionRows("MBR-1", null, 20, 0)).thenReturn(List.of(new MemberTransactionRow(
                "ORD-TXN-1",
                "MALL",
                "WECHAT",
                "miniProgram",
                "园区门店",
                19900L,
                100L,
                "success",
                OffsetDateTime.parse("2026-06-20T11:00:00+08:00")
        )));
        when(mapper.findGrowthRecordRowsByMemberNo("MBR-1", 20, 0)).thenReturn(List.of(new MemberGrowthRecordRow(
                "GR-1",
                "MBR-1",
                "mallOrder",
                "ORD-POINT-1",
                "积分变动",
                20L,
                10L,
                "increase",
                "active",
                200L,
                null,
                "园区门店",
                "运营A",
                "POS-1",
                OffsetDateTime.parse("2026-06-20T12:00:00+08:00"),
                null
        )));
        when(mapper.findChangeRecordRows(eq("MBR-1"), any(), any(), any(), any(), anyInt(), anyInt())).thenReturn(List.of());
        when(mapper.findBenefitRows(null, null, 200, 0)).thenReturn(List.of());
        when(mapper.findProfileCouponPackageRows("MBR-1", 200, 0)).thenReturn(List.of());

        var profile = repository.findProfile("MBR-1");

        assertThat(profile.couponHoldings()).singleElement().satisfies(item -> {
            assertThat(item.businessNo()).isEqualTo("ORD-COUPON-1");
            assertThat(item.orderNo()).isEqualTo("ORD-COUPON-1");
            assertThat(item.orderNoDisplay()).isEqualTo("ORD-COUPON-1");
        });
        assertThat(profile.transactionRecords()).singleElement().satisfies(item -> {
            assertThat(item.orderNo()).isEqualTo("ORD-TXN-1");
            assertThat(item.orderNoDisplay()).isEqualTo("ORD-TXN-1");
            assertThat(item.cardNo()).isEqualTo("MBR-1");
            assertThat(item.discountAmountCent()).isEqualTo(100L);
            assertThat(item.statusDisplay()).isEqualTo("成功");
        });
        assertThat(profile.pointsRecords()).singleElement().satisfies(item -> {
            assertThat(item.cardNo()).isEqualTo("MBR-1");
            assertThat(item.orderNo()).isEqualTo("ORD-POINT-1");
            assertThat(item.orderNoDisplay()).isEqualTo("ORD-POINT-1");
            assertThat(item.sourceDisplay()).isEqualTo("商城订单");
        });
    }

    @Test
    void findProfileShouldExposeRealCouponPackageInstanceFields() {
        when(mapper.findProfileRowByMemberNo("MBR-1", null, null)).thenReturn(memberProfileRow("MBR-1", "86", "13800138000"));
        when(mapper.findProfileCouponPackageRows("MBR-1", 200, 0)).thenReturn(List.of(new MemberProfileCouponPackageRow(
                "PKG-HKP-001",
                "PKG-HKP-001",
                "PKG-TPL-001",
                "游客增长券包",
                "Hello Kitty Park",
                "MBR-1",
                "freeClaimActivity",
                "ACT-HKP-001",
                "游客增长活动",
                "BIZ-HKP-001",
                "[\"CP-HKP-001\",\"CP-HKP-002\"]",
                2,
                1L,
                OffsetDateTime.parse("2026-07-03T10:00:00+08:00"),
                OffsetDateTime.parse("2026-07-31T23:59:59+08:00"),
                OffsetDateTime.parse("2026-07-03T10:05:00+08:00"),
                "partiallyUsed",
                "游客增长活动"
        )));

        var profile = repository.findProfile("MBR-1");

        assertThat(profile.couponPackages()).singleElement().satisfies(item -> {
            assertThat(item.packageNo()).isEqualTo("PKG-HKP-001");
            assertThat(item.packageInstanceId()).isEqualTo("PKG-HKP-001");
            assertThat(item.memberNo()).isEqualTo("MBR-1");
            assertThat(item.couponNos()).containsExactly("CP-HKP-001", "CP-HKP-002");
            assertThat(item.couponInstanceCount()).isEqualTo(2);
            assertThat(item.redeemedCouponCount()).isEqualTo(1L);
            assertThat(item.businessNo()).isEqualTo("BIZ-HKP-001");
            assertThat(item.businessNoDisplay()).isEqualTo("BIZ-HKP-001");
            assertThat(item.packageStatus()).isEqualTo("partiallyUsed");
            assertThat(item.packageStatusDisplay()).isEqualTo("部分使用");
            assertThat(item.sourceActivityName()).isEqualTo("游客增长活动");
        });
    }

    @Test
    void findGrowthRecordsShouldExposeBizNoDisplayAlias() {
        when(mapper.countGrowthRecords("订单")).thenReturn(1L);
        when(mapper.findGrowthRecordRows("订单", 1, 0)).thenReturn(List.of(new MemberGrowthRecordRow(
                "GR-2",
                "MBR-2",
                "mallOrder",
                "ORD-GROWTH-1",
                "成长值记录",
                30L,
                15L,
                "increase",
                "active",
                300L,
                null,
                "园区门店",
                "运营B",
                "POS-2",
                OffsetDateTime.parse("2026-06-20T13:00:00+08:00"),
                "备注"
        )));

        var result = repository.findGrowthRecords("订单", 1, 1);

        assertThat(result.list()).singleElement().satisfies(item -> {
            assertThat(item.bizNo()).isEqualTo("ORD-GROWTH-1");
            assertThat(item.bizNoDisplay()).isEqualTo("ORD-GROWTH-1");
        });
    }

    @Test
    void findLevelsShouldFilterByMemberSchemeId() {
        when(mapper.findMemberSchemes(null, null, 50_000, 0))
                .thenReturn(List.of(memberSchemeRow("scheme_family", "亲子成长方案")));
        when(mapper.findGrowthSchemeRows(null, null, null, 50_000, 0))
                .thenReturn(List.of(growthSchemeRow("growth_default_trade", "scheme_family", List.of("L1", "L2"))));
        when(mapper.findLevelRows(null, null, 50_000, 0))
                .thenReturn(List.of(levelRow("L1", "入门会员"), levelRow("L9", "游客会员")));

        var result = repository.findLevels(null, "scheme_family", null, 1, 20);

        assertThat(result.total()).isEqualTo(1);
        assertThat(result.list()).singleElement().satisfies(level -> {
            assertThat(level.levelCode()).isEqualTo("L1");
            assertThat(level.memberSchemeIds()).containsExactly("scheme_family");
            assertThat(level.memberSchemeNames()).containsExactly("亲子成长方案");
        });
    }

    @Test
    void findBenefitsShouldFilterByMemberSchemeId() {
        when(mapper.findMemberSchemes(null, null, 50_000, 0))
                .thenReturn(List.of(memberSchemeRow("scheme_family", "亲子成长方案")));
        when(mapper.findGrowthSchemeRows(null, null, null, 50_000, 0))
                .thenReturn(List.of(growthSchemeRow("growth_default_trade", "scheme_family", List.of("L1"))));
        when(mapper.findBenefitRows(null, null, 50_000, 0))
                .thenReturn(List.of(
                        benefitRow("BEN-1", "L1", List.of("L1")),
                        benefitRow("BEN-9", "L9", List.of("L9"))
                ));

        var result = repository.findBenefits(null, "scheme_family", null, 1, 20);

        assertThat(result.total()).isEqualTo(1);
        assertThat(result.list()).singleElement().satisfies(benefit -> {
            assertThat(benefit.benefitNo()).isEqualTo("BEN-1");
            assertThat(benefit.memberSchemeIds()).containsExactly("scheme_family");
            assertThat(benefit.memberSchemeNames()).containsExactly("亲子成长方案");
        });
    }

    @Test
    void findGrowthSchemesShouldIncludeLinkedGrowthScheme() {
        when(mapper.findMemberSchemes(null, null, 50_000, 0))
                .thenReturn(List.of(memberSchemeRow("scheme_family", "亲子成长方案")));
        when(mapper.findGrowthSchemeRows(null, null, null, 50_000, 0))
                .thenReturn(List.of(growthSchemeRow("growth_default_trade", null, List.of("L1"))));

        var result = repository.findGrowthSchemes(null, "scheme_family", null, null, 1, 20);

        assertThat(result.total()).isEqualTo(1);
        assertThat(result.list()).singleElement().satisfies(scheme -> assertThat(scheme.schemeId()).isEqualTo("growth_default_trade"));
    }

    @Test
    void schemeConfigurationShouldAggregateSchemeScopedOptions() {
        when(mapper.findMemberSchemeByIdentity("scheme_family"))
                .thenReturn(memberSchemeRow("scheme_family", "亲子成长方案"));
        when(mapper.findMemberSchemes(null, null, 50_000, 0))
                .thenReturn(List.of(memberSchemeRow("scheme_family", "亲子成长方案")));
        when(mapper.findGrowthSchemeRows(null, null, null, 50_000, 0))
                .thenReturn(List.of(growthSchemeRow("growth_default_trade", "scheme_family", List.of("L1"))));
        when(mapper.findLevelRows(null, null, 50_000, 0))
                .thenReturn(List.of(levelRow("L1", "入门会员")));
        when(mapper.findBenefitRows(null, null, 50_000, 0))
                .thenReturn(List.of(benefitRow("BEN-1", "L1", List.of("L1"))));
        when(mapper.findStoreOptions(null, null, 1000))
                .thenReturn(List.of(new MemberAdminMapper.StoreOptionRow("STORE-1", "乐园门店", "selfStore", "self")));

        Map<String, Object> result = repository.schemeConfiguration("scheme_family");

        assertThat(result.get("scheme")).isInstanceOf(Map.class);
        assertThat((List<?>) result.get("levels")).hasSize(1);
        assertThat((List<?>) result.get("benefits")).hasSize(1);
        assertThat((List<?>) result.get("growthSchemes")).hasSize(1);
        assertThat((List<?>) result.get("joinStores")).hasSize(1);
        assertThat((List<?>) result.get("allStores")).hasSize(1);
    }

    @Test
    void entryItemViewSerializationShouldOmitNullNumericFields() throws Exception {
        EntryItemView view = new EntryItemView(
                "MOCKCRM_P1_GROUP_SERVICE",
                "SERVICE",
                "团队预约专属客服",
                "企业/团队会员专属接待服务",
                "https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_lobby_pool.jpg",
                "https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_lobby_pool.jpg",
                "PAGE",
                "/pages/member/service/group",
                null,
                null,
                null,
                null,
                200,
                178,
                22,
                3,
                "service",
                List.of("L3", "L4"),
                "企业",
                "服务",
                110,
                List.of(),
                "{\"scene\":\"groupService\",\"mock\":true}",
                "<p>团队预约专属客服，UAT 测试数据。</p>",
                "UAT P1 团队服务入口",
                "published",
                List.of("miniProgram", "admin"),
                "2026-06-01 00:00",
                "2026-12-31 23:59",
                "实业部运营",
                "2026-06-21 02:37"
        );

        String json = new ObjectMapper().writeValueAsString(view);

        assertThat(json)
                .doesNotContain("\"priceCent\"")
                .doesNotContain("\"originalPriceCent\"")
                .doesNotContain("\"pointsCost\"")
                .doesNotContain("\"originalPointsCost\"");
        assertThat(json)
                .contains("\"stockTotal\":200")
                .contains("\"stockAvailable\":178")
                .contains("\"limitPerMember\":3");
    }

    private MemberExportTaskRow exportTaskRow(String taskId, String status, String downloadUrl) {
        return exportTaskRow(taskId, status, downloadUrl, 0L, 12L);
    }

    private MemberExportTaskRow exportTaskRow(
            String taskId,
            String status,
            String downloadUrl,
            long processedCount,
            long totalCount
    ) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-12T16:00:00+08:00");
        return new MemberExportTaskRow(
                taskId,
                "会员档案导出-20260612160000",
                "profiles",
                "xlsx",
                status,
                totalCount,
                processedCount,
                null,
                null,
                "客服A",
                downloadUrl,
                null,
                null,
                null,
                "{}",
                "[]",
                null,
                null,
                null,
                now,
                now
        );
    }

    private MemberSchemeRow memberSchemeRow(String schemeId, String schemeName) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-12T16:00:00+08:00");
        return new MemberSchemeRow(
                schemeId,
                schemeName,
                "enabled",
                now,
                null,
                "{\"linkedGrowthSchemeId\":\"growth_default_trade\"}",
                "{\"pointsExpireMode\":\"calendarYear\"}",
                "retain",
                "autoIssue",
                "运营A",
                now,
                now
        );
    }

    private MemberLevelRow levelRow(String levelCode, String levelName) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-12T16:00:00+08:00");
        return new MemberLevelRow(
                levelCode,
                levelName,
                1,
                0L,
                1.0,
                365,
                365,
                30,
                "retain",
                "[]",
                "#FFC23D",
                null,
                1,
                "published",
                "[\"miniProgram\"]",
                now,
                null,
                "等级说明",
                now
        );
    }

    private MemberBenefitRow benefitRow(String benefitNo, String levelCode, List<String> targetLevelCodes) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-12T16:00:00+08:00");
        return new MemberBenefitRow(
                benefitNo,
                levelCode,
                writeJson(targetLevelCodes),
                "COUPON",
                "权益标题",
                "权益摘要",
                null,
                null,
                1,
                "权益说明",
                "[]",
                "[]",
                "autoIssue",
                1,
                "year",
                30,
                0,
                0,
                now,
                "[]",
                "[]",
                "published",
                "[\"miniProgram\"]",
                now,
                null,
                "运营A",
                now
        );
    }

    private MemberGrowthSchemeRow growthSchemeRow(String schemeId, String memberSchemeId, List<String> levelCodes) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-12T16:00:00+08:00");
        return new MemberGrowthSchemeRow(
                schemeId,
                "成长值方案",
                memberSchemeId,
                memberSchemeId == null ? null : "亲子成长方案",
                "enabled",
                "published",
                writeJson(levelCodes),
                "[\"orderPaid\"]",
                "paidAmount",
                100L,
                10L,
                true,
                1.0,
                "never",
                null,
                null,
                null,
                null,
                null,
                "retain",
                "[]",
                "[\"miniProgram\"]",
                now,
                null,
                "成长值说明",
                "运营A",
                now
        );
    }

    private String writeJson(Object value) {
        try {
            return new ObjectMapper().writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private MemberProfileRow memberProfileRow(String memberNo, String phoneCountryCode, String phone) {
        return memberProfileRow(memberNo, phoneCountryCode, phone, "offlineManual", null, "active");
    }

    private MemberProfileRow memberProfileRow(
            String memberNo,
            String phoneCountryCode,
            String phone,
            String sourceChannel,
            String memberTags,
            String status
    ) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-12T16:00:00+08:00");
        return new MemberProfileRow(
                memberNo,
                "WECHAT",
                null,
                null,
                "member",
                "顾悠悠",
                null,
                phoneCountryCode,
                phone,
                null,
                null,
                null,
                null,
                (LocalDate) null,
                null,
                null,
                null,
                null,
                sourceChannel,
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
                "普通会员",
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
                0L,
                null,
                null,
                null,
                null,
                0L,
                memberTags,
                null,
                null,
                false,
                false,
                null,
                status,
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
