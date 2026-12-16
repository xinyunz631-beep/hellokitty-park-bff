package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.marketing.MarketingAdminRecords;
import com.example.hellokitty.adminconfig.repository.MarketingAdminRepository.RecordType;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.MarketingRow;
import com.example.hellokitty.adminconfig.mapper.MarketingAdminMapper.MemberProfileRow;
import com.example.hellokitty.adminconfig.service.AdminExportTaskDispatcher;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage;
import com.example.hellokitty.common.error.BizException;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MarketingAdminRepositoryTest {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final MarketingAdminMapper mapper = mock(MarketingAdminMapper.class);

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final AdminExportTaskDispatcher exportTaskDispatcher = mock(AdminExportTaskDispatcher.class);

    private final AdminExportFileStorage exportStorage = mock(AdminExportFileStorage.class);

    private final MarketingAdminRepository repository = new MarketingAdminRepository(
            mapper,
            objectMapper,
            exportTaskDispatcher,
            exportStorage
    );

    @Test
    void couponTemplateUpdateShouldSanitizeAndSyncDisplayTexts() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_template", "coupon_tpl_1"),
                new LinkedHashMap<>(Map.of(
                        "couponTemplateId", "coupon_tpl_1",
                        "couponName", "新人礼-小礼物",
                        "couponType", "gift",
                        "thresholdAmountCent", 0
                ))
        ));
        when(mapper.upsertPromotionCouponTemplate(any(), any(), any(), any(), any(), anyLong(), anyLong(), any(), any(), any(), any(), any(), any(), any(), any(), any(), anyBoolean(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(1);

        repository.update(RecordType.COUPON_TEMPLATE, "coupon_tpl_1", new LinkedHashMap<>(Map.of(
                "usageThresholdText", " 凭新人礼券领取，每张券限领一次 ",
                "applicableScopeText", "园内顽乐馆店铺领取",
                "claimSourceText", "会员新人礼",
                "usageInstructionHtml", "<p onclick=\"alert(1)\">领取须知</p><script>alert(2)</script><p>请出示会员码</p>"
        )));

        org.mockito.ArgumentCaptor<String> threshold = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.ArgumentCaptor<String> scope = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.ArgumentCaptor<String> source = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.ArgumentCaptor<String> html = org.mockito.ArgumentCaptor.forClass(String.class);
verify(mapper).upsertPromotionCouponTemplate(anyString(), anyString(), anyString(), anyString(), anyString(), anyLong(), anyLong(), any(), any(), anyString(), any(), anyString(), any(), anyString(), any(), anyString(), anyBoolean(), any(), any(), any(), any(), any(), any(), 
                threshold.capture(), scope.capture(), source.capture(), html.capture(),
                any(), any(), any());
        assertThat(threshold.getValue()).isEqualTo("凭新人礼券领取，每张券限领一次");
        assertThat(scope.getValue()).isEqualTo("园内顽乐馆店铺领取");
        assertThat(source.getValue()).isEqualTo("会员新人礼");
        assertThat(html.getValue())
                .doesNotContain("onclick")
                .doesNotContain("<script>")
                .contains("<p>领取须知</p>")
                .contains("<p>请出示会员码</p>");
        Map<String, Object> detail = repository.detail(RecordType.COUPON_TEMPLATE, "coupon_tpl_1");
        assertThat(detail.get("usageThresholdText")).isEqualTo("凭新人礼券领取，每张券限领一次");
        assertThat(detail.get("usageInstructionHtml")).isEqualTo(html.getValue());
    }

    @Test
    void couponTemplateUpdateShouldRejectOverlongDisplayText() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_template", "coupon_tpl_2"),
                new LinkedHashMap<>(Map.of(
                        "couponTemplateId", "coupon_tpl_2",
                        "couponName", "新人礼-小礼物",
                        "couponType", "gift"
                ))
        ));

        assertThatThrownBy(() -> repository.update(RecordType.COUPON_TEMPLATE, "coupon_tpl_2", Map.of(
                "usageThresholdText", "长".repeat(501)
        )))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("500");
    }

    @Test
    void grantPackageCreatesPackageGrantTaskAndMemberCouponInstance() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_package", "package_1"),
                new LinkedHashMap<>(Map.of(
                        "packageId", "package_1",
                        "packageName", "生日券包",
                        "packageStockMode", "finite",
                        "availableStock", 10,
                        "issuedPackageCount", 0,
                        "instanceCount", 0,
                        "packageItems", List.of(Map.of(
                                "couponTemplateId", "coupon_tpl_1",
                                "batchId", "batch_1",
                                "quantity", 1
                        ))
                ))
        ));
        when(mapper.findMemberProfileByPhone("13800138000"))
                .thenReturn(new MemberProfileRow("MBR-001", "顾悠悠", "13800138000", "wx-user-001"));
        when(mapper.upsertIssueTask(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), anyString(),
                anyString(), any())).thenReturn(1);
        when(mapper.insertCouponInstance(anyString(), anyString(), eq("MBR-001"), eq("coupon_tpl_1"),
                anyString(), eq("AVAILABLE"), any(), any(), anyString(), eq("PACKAGE_GRANT"), anyString(), any())).thenReturn(1);
        when(mapper.insertIssueRecipient(anyString(), anyString(), eq(0), eq("MBR-001"),
                eq("13800138000"), anyString(), eq("coupon_tpl_1"), eq("SUCCESS"), any(),
                anyString(), any())).thenReturn(1);
        when(mapper.insertIssueFlowLog(anyString(), anyString(), anyString(), anyString(), eq("COUPON_ISSUED"),
                eq("SUCCESS"), anyString(), anyString(), anyString(), any())).thenReturn(1);

        Map<String, Object> response = repository.grantPackage("package_1", Map.of(
                "mobile", "13800138000",
                "sendNumber", 1,
                "remark", "客服补发",
                "items", List.of(Map.of(
                        "couponTemplateId", "coupon_tpl_override",
                        "batchId", "batch_override",
                        "quantity", 9
                ))
        ));

        verify(mapper).findMemberProfileByPhone("13800138000");
        verify(mapper).insertCouponInstance(anyString(), anyString(), eq("MBR-001"), eq("coupon_tpl_1"),
                anyString(), eq("AVAILABLE"), any(), any(), anyString(), eq("PACKAGE_GRANT"), anyString(), any());
        verify(mapper).insertIssueRecipient(anyString(), anyString(), eq(0), eq("MBR-001"),
                eq("13800138000"), anyString(), eq("coupon_tpl_1"), eq("SUCCESS"), any(),
                anyString(), any());
        Map<String, Object> packageView = repository.detail(MarketingAdminRepository.RecordType.COUPON_PACKAGE, "package_1");
        assertThat(packageView.get("availableStock")).isEqualTo(9);
        assertThat(packageView.get("instanceCount")).isEqualTo(1);
        assertThat(response.get("successCount")).isEqualTo(1);
        assertThat(response.get("packageNos")).asList().hasSize(1);
        assertThat(response).doesNotContainKeys("openId", "externalUserId", "memberId");
    }

    @Test
    void grantPackageFailsWhenTemplateHasNoPackageItems() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_package", "package_1"),
                new LinkedHashMap<>(Map.of(
                        "packageId", "package_1",
                        "packageName", "空券包",
                        "packageStockMode", "finite",
                        "availableStock", 10,
                        "issuedPackageCount", 0,
                        "instanceCount", 0,
                        "packageItems", List.of()
                ))
        ));
        when(mapper.findMemberProfileByPhone("13800138000"))
                .thenReturn(new MemberProfileRow("MBR-001", "顾悠悠", "13800138000", "wx-user-001"));

        assertThatThrownBy(() -> repository.grantPackage("package_1", Map.of(
                "mobile", "13800138000",
                "sendNumber", 1
        )))
                .isInstanceOf(Exception.class)
                .hasMessage("券包未配置包内券，不能赠送")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_COUPON_PACKAGE_ITEMS_REQUIRED");

        verify(mapper, never()).insertCouponInstance(anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), any(), any(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void generateCodesIgnoresRequestedCodePrefixAndUsesDefaultStatus() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_template", "coupon_template"),
                publishedCouponTemplate("coupon_template")
        ));

        List<MarketingAdminRecords.MarketingRecord> records = repository.generateCodes(Map.of(
                "batchId", "batch_1",
                "couponTemplateId", "coupon_template",
                "codePrefix", "FAST",
                "generateTotal", 2,
                "defaultCodeStatus", "locked"
        ));

        assertThat(records).hasSize(2);
        String codeRecordId = String.valueOf(records.getFirst().get("codeRecordId"));
        Map<String, Object> codeRecord = repository.detail(MarketingAdminRepository.RecordType.COUPON_CODE, codeRecordId);
        assertThat(String.valueOf(codeRecord.get("couponNo"))).matches("\\d{16}");
        assertThat(String.valueOf(codeRecord.get("exchangeCode"))).matches("[A-Z]{4}\\d{2}");
        assertThat(codeRecord.get("codeStatus")).isEqualTo("locked");
    }

    @Test
    void couponCodesAcceptsPageSizeUpTo5000() {
        when(mapper.countCouponCodeRecords(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull()
        )).thenReturn(0L);
        when(mapper.findCouponCodeRecords(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                eq(5000), eq(0)
        )).thenReturn(List.of());

        repository.couponCodes(Map.of("page", "1", "size", "20000"));

        verify(mapper).findCouponCodeRecords(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                eq(5000), eq(0)
        );
    }

    @Test
    void couponCodeBatchLedgersMapsAggregatedRows() {
        OffsetDateTime createdAt = OffsetDateTime.parse("2026-09-09T07:16:00+08:00");
        when(mapper.findCouponCodeBatchLedgers()).thenReturn(List.of(
                new MarketingAdminMapper.CouponCodeBatchLedgerRow(
                        "GEN_1",
                        "GEN_1",
                        "招行合作券",
                        "发券批次",
                        "self",
                        "门票5折券",
                        "batch_1",
                        4L,
                        1L,
                        3L,
                        0L,
                        createdAt,
                        "运营"
                )
        ));

        List<MarketingAdminRecords.MarketingRecord> ledgers = repository.couponCodeBatchLedgers();

        assertThat(ledgers).hasSize(1);
        assertThat(ledgers.getFirst().get("batchKey")).isEqualTo("GEN_1");
        assertThat(ledgers.getFirst().get("batchName")).isEqualTo("招行合作券");
        assertThat(ledgers.getFirst().get("exportTotal")).isEqualTo(4L);
        assertThat(ledgers.getFirst().get("redeemedCount")).isEqualTo(1L);
        assertThat(ledgers.getFirst().get("unassignedCount")).isEqualTo(3L);
        assertThat(ledgers.getFirst().get("usedRate")).isEqualTo("25%");
        assertThat(ledgers.getFirst().get("operator")).isEqualTo("运营");
        assertThat(ledgers.getFirst().get("createdAt")).isEqualTo("2026-09-09 07:16");
    }

    @Test
    void generateCodesCreatesShortExchangeCodeSeparateFromInternalCouponNo() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_template", "coupon_template"),
                publishedCouponTemplate("coupon_template")
        ));

        List<MarketingAdminRecords.MarketingRecord> records = repository.generateCodes(Map.of(
                "batchId", "batch_1",
                "couponTemplateId", "coupon_template",
                "codePrefix", "BATCHCOUPONC",
                "generateTotal", 1,
                "defaultCodeStatus", "available"
        ));

        assertThat(records).hasSize(1);
        Map<String, Object> record = records.getFirst();
        String couponNo = String.valueOf(record.get("couponNo"));
        String exchangeCode = String.valueOf(record.get("exchangeCode"));
        assertThat(couponNo).matches("\\d{16}");
        assertThat(exchangeCode).matches("[A-Z]{4}\\d{2}");
        assertThat(exchangeCode).isNotEqualTo(couponNo);
        assertThat(record.get("exchangeCodeDisplay")).isEqualTo(exchangeCode);
        assertThat(record.get("legacyExchangeCode")).isEqualTo(couponNo);
        verify(mapper).upsertPromotionExchangeCode(
                eq(exchangeCode),
                eq("coupon_template"),
                eq("AVAILABLE"),
                isNull(),
                anyString(),
                any()
        );
    }

    @Test
    void generateCodesRejectsOverMaxBatchSize() {
        assertThatThrownBy(() -> repository.generateCodes(Map.of(
                "batchId", "batch_1",
                "couponTemplateId", "coupon_template",
                "generateTotal", 100_001
        )))
                .isInstanceOf(BizException.class)
                .hasMessage("单次最多生成或导入 100000 张券码")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_COUPON_CODE_BATCH_TOO_LARGE");
    }

    @Test
    void generateCodesRejectsOfflineCouponTemplate() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_template", "coupon_tpl_offline"),
                offlineCouponTemplate("coupon_tpl_offline")
        ));

        assertThatThrownBy(() -> repository.generateCodes(Map.of(
                "batchId", "batch_1",
                "couponTemplateId", "coupon_tpl_offline",
                "generateTotal", 1
        )))
                .isInstanceOf(BizException.class)
                .hasMessage("券码绑定的券模板未发布，不能生成或导入兑换码")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_COUPON_CODE_TEMPLATE_UNAVAILABLE");

        verify(mapper, never()).upsertPromotionExchangeCode(anyString(), anyString(), anyString(), any(), anyString(), any());
    }

    @Test
    void importCodesRejectsOfflineCouponTemplate() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_template", "coupon_tpl_offline"),
                offlineCouponTemplate("coupon_tpl_offline")
        ));

        assertThatThrownBy(() -> repository.importCodes(Map.of(
                "batchId", "batch_1",
                "couponTemplateId", "coupon_tpl_offline",
                "importTotal", 1,
                "exchangeCode", "HKPTEST01"
        )))
                .isInstanceOf(BizException.class)
                .hasMessage("券码绑定的券模板未发布，不能生成或导入兑换码")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_COUPON_CODE_TEMPLATE_UNAVAILABLE");

        verify(mapper, never()).upsertPromotionExchangeCode(anyString(), anyString(), anyString(), any(), anyString(), any());
    }

    @Test
    void generateCodesStillIgnoresLegacyResultFields() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_template", "coupon_template"),
                publishedCouponTemplate("coupon_template")
        ));

        List<MarketingAdminRecords.MarketingRecord> records = repository.generateCodes(new LinkedHashMap<>(Map.of(
                "batchId", "batch_1",
                "couponTemplateId", "coupon_template",
                "generateTotal", 2,
                "codePrefix", "FAST",
                "successCount", 9,
                "failedCount", 4,
                "fileName", "legacy.xlsx"
        )));

        assertThat(records).hasSize(2);
        String codeRecordId = String.valueOf(records.getFirst().get("codeRecordId"));
        Map<String, Object> codeRecord = repository.detail(MarketingAdminRepository.RecordType.COUPON_CODE, codeRecordId);
        assertThat(codeRecord.get("importFileName")).isNull();
        assertThat(String.valueOf(codeRecord.get("couponNo"))).startsWith("FAST");
    }

    @Test
    void importCodesUsesRequestedPrefixAndFileName() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_template", "coupon_template_1"),
                publishedCouponTemplate("coupon_template_1")
        ));

        List<MarketingAdminRecords.MarketingRecord> records = repository.importCodes(new LinkedHashMap<>(Map.of(
                "batchId", "batch_2",
                "couponTemplateId", "coupon_template_1",
                "importTotal", 1,
                "codePrefix", "THIRD",
                "defaultCodeStatus", "available",
                "fileName", "third-party.xlsx",
                "importBatchName", "合作方导入批次",
                "providerName", "外部合作渠道"
        )));

        assertThat(records).hasSize(1);
        assertThat(String.valueOf(records.getFirst().get("couponNo"))).startsWith("THIRD");
        assertThat(records.getFirst().get("codeStatus")).isEqualTo("available");
        assertThat(records.getFirst().get("importFileName")).isEqualTo("third-party.xlsx");
        assertThat(records.getFirst().get("importBatchNo")).isEqualTo("合作方导入批次");
    }

    @Test
    void createCouponPackageIgnoresManagedFieldsAndGeneratesIdentity() throws Exception {
        installRecordStore(Map.of());

        Map<String, Object> payload = baseCouponPackagePayload();
        payload.put("packageId", "manual_package");
        payload.put("packageCode", "manual_package");
        payload.put("publishStatus", "published");
        payload.put("packageStatus", "active");
        payload.put("lockStatus", "locked");
        payload.put("packageCostAmount", 8888);
        payload.put("availableStock", 99);
        payload.put("batchCount", 8);
        payload.put("instanceCount", 7);
        payload.put("issuedPackageCount", 6);
        payload.put("redeemedPackageCount", 5);
        payload.put("linkedBatchIds", List.of("batch_1"));
        payload.put("linkedActivityIds", List.of("activity_1"));
        payload.put("linkedCampaignIds", List.of("campaign_1"));
        payload.put("riskTags", List.of("高风险"));
        payload.put("memberRecords", List.of(Map.of("packageNo", "PKG001")));
        payload.put("packageItems", List.of(new LinkedHashMap<>(Map.of(
                "itemId", "manual_item",
                "couponTemplateId", "coupon_tpl_1",
                "quantity", 1,
                "validityType", "fixed",
                "effectStartAt", "2026-06-20 10:00",
                "effectEndAt", "2026-06-30 10:00",
                "effectType", "fixedHour",
                "effectDelayHours", 8
        ))));

        Map<String, Object> response = repository.create(
                MarketingAdminRepository.RecordType.COUPON_PACKAGE,
                payload
        );

        assertThat(String.valueOf(response.get("packageId"))).startsWith("package_");
        assertThat(response.get("packageId")).isNotEqualTo("manual_package");
        assertThat(response.get("packageCode")).isEqualTo(response.get("packageId"));
        assertThat(response.get("publishStatus")).isEqualTo("draft");
        assertThat(response.get("packageStatus")).isEqualTo("draft");
        assertThat(response.get("lockStatus")).isEqualTo("editable");
        assertThat(response.get("availableStock")).isEqualTo(12);
        assertThat(response.get("batchCount")).isEqualTo(0);
        assertThat(response.get("instanceCount")).isEqualTo(0);
        assertThat(response.get("issuedPackageCount")).isEqualTo(0);
        assertThat(response.get("redeemedPackageCount")).isEqualTo(0);
        assertThat(response.get("linkedBatchIds")).asList().isEmpty();
        assertThat(response.get("linkedActivityIds")).asList().isEmpty();
        assertThat(response.get("linkedCampaignIds")).asList().isEmpty();
        assertThat(response.get("riskTags")).asList().isEmpty();
        assertThat(response.get("memberRecords")).asList().isEmpty();
        assertThat(((Map<?, ?>) ((List<?>) response.get("packageItems")).get(0)).get("itemId")).isNotEqualTo("manual_item");
    }

    @Test
    void createCouponPackageRejectsMissingChannels() throws Exception {
        installRecordStore(Map.of());

        Map<String, Object> payload = baseCouponPackagePayload();
        payload.remove("channels");

        assertThatThrownBy(() -> repository.create(MarketingAdminRepository.RecordType.COUPON_PACKAGE, payload))
                .isInstanceOf(BizException.class)
                .hasMessage("channels 不能为空")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_COUPON_PACKAGE_FIELD_REQUIRED");
    }

    @Test
    void createCampaignIgnoresManualIdentityAndBackfillsActivityCode() throws Exception {
        installRecordStore(Map.of());

        Map<String, Object> payload = baseCampaignPayload();
        payload.put("campaignId", "manual_campaign");
        payload.put("activityCode", "manual_activity_code");

        Map<String, Object> response = repository.create(
                MarketingAdminRepository.RecordType.CAMPAIGN,
                payload
        );

        assertThat(String.valueOf(response.get("campaignId"))).startsWith("campaign_");
        assertThat(response.get("campaignId")).isNotEqualTo("manual_campaign");
        assertThat(response.get("activityCode")).isEqualTo(response.get("campaignId"));
    }

    @Test
    void createCouponBatchRejectsMissingBatchType() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_template", "coupon_tpl_1"),
                new LinkedHashMap<>(Map.of(
                        "couponTemplateId", "coupon_tpl_1",
                        "title", "夏日满减券"
                ))
        ));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("batchName", "夏日投放批次");
        payload.put("templateId", "coupon_tpl_1");
        payload.put("stockLimitMode", "finite");
        payload.put("totalStock", 100);
        payload.put("sendNumber", 2);
        payload.put("budgetAmount", 20000);
        payload.put("validityType", "followTemplate");
        payload.put("effectType", "immediate");
        payload.put("startAt", "2026-06-20 10:00");
        payload.put("channels", List.of("miniProgram"));

        assertThatThrownBy(() -> repository.create(MarketingAdminRepository.RecordType.COUPON_BATCH, payload))
                .isInstanceOf(BizException.class)
                .hasMessage("batchType 不能为空")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_COUPON_BATCH_FIELD_REQUIRED");
    }

    @Test
    void createCouponBatchRejectsMissingChannels() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_template", "coupon_tpl_1"),
                new LinkedHashMap<>(Map.of(
                        "couponTemplateId", "coupon_tpl_1",
                        "title", "夏日满减券"
                ))
        ));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("batchName", "夏日投放批次");
        payload.put("templateId", "coupon_tpl_1");
        payload.put("batchType", "claim");
        payload.put("stockLimitMode", "finite");
        payload.put("totalStock", 100);
        payload.put("sendNumber", 2);
        payload.put("budgetAmount", 20000);
        payload.put("validityType", "fixed");
        payload.put("effectType", "immediate");
        payload.put("startAt", "2026-06-20 10:00");

        assertThatThrownBy(() -> repository.create(MarketingAdminRepository.RecordType.COUPON_BATCH, payload))
                .isInstanceOf(BizException.class)
                .hasMessage("channels 不能为空")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_COUPON_BATCH_FIELD_REQUIRED");
    }

    @Test
    void createCouponBatchRequiresExplicitBusinessDecisionsAndDerivesTemplateIdentity() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_template", "coupon_tpl_1"),
                new LinkedHashMap<>(Map.of(
                        "couponTemplateId", "coupon_tpl_1",
                        "title", "夏日满减券"
                ))
        ));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("batchName", "夏日投放批次");
        payload.put("templateId", "coupon_tpl_1");
        payload.put("batchType", "targeted");
        payload.put("stockLimitMode", "unlimited");
        payload.put("sendNumber", 2);
        payload.put("budgetAmount", 20000);
        payload.put("validityType", "afterIssue");
        payload.put("validDaysAfterIssue", 30);
        payload.put("effectType", "fixedHour");
        payload.put("effectDelayHours", 0);
        payload.put("startAt", "2026-06-20 10:00");
        payload.put("channels", List.of("miniProgram", "crm"));

        Map<String, Object> response = repository.create(MarketingAdminRepository.RecordType.COUPON_BATCH, payload);

        assertThat(String.valueOf(response.get("batchId"))).startsWith("batch_");
        assertThat(response.get("batchName")).isEqualTo("夏日投放批次");
        assertThat(response.get("templateId")).isEqualTo("coupon_tpl_1");
        assertThat(response.get("templateTitle")).isEqualTo("夏日满减券");
        assertThat(response.get("batchType")).isEqualTo("targeted");
        assertThat(response.get("stockLimitMode")).isEqualTo("unlimited");
        assertThat(response.get("totalStock")).isEqualTo(0);
        assertThat(response.get("sendNumber")).isEqualTo(2);
        assertThat(response.get("budgetAmount")).isEqualTo(20000);
        assertThat(response.get("validityType")).isEqualTo("afterIssue");
        assertThat(response.get("validDaysAfterIssue")).isEqualTo(30);
        assertThat(response.get("effectType")).isEqualTo("fixedHour");
        assertThat(response.get("effectDelayHours")).isEqualTo(0);
        assertThat(response.get("channels")).asList().containsExactly("miniProgram", "crm");
        assertThat(response.get("approvalStatus")).isEqualTo("draft");
        assertThat(response.get("batchStatus")).isEqualTo("draft");
        assertThat(response.get("riskLevel")).isEqualTo("normal");
    }

    @Test
    void createCouponBatchIgnoresManualBatchIdentity() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_template", "coupon_tpl_1"),
                new LinkedHashMap<>(Map.of(
                        "couponTemplateId", "coupon_tpl_1",
                        "title", "夏日满减券"
                ))
        ));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("batchId", "manual_batch_id");
        payload.put("batchName", "夏日投放批次");
        payload.put("templateId", "coupon_tpl_1");
        payload.put("batchType", "targeted");
        payload.put("stockLimitMode", "unlimited");
        payload.put("sendNumber", 2);
        payload.put("budgetAmount", 20000);
        payload.put("validityType", "afterIssue");
        payload.put("validDaysAfterIssue", 30);
        payload.put("effectType", "fixedHour");
        payload.put("effectDelayHours", 0);
        payload.put("startAt", "2026-06-20 10:00");
        payload.put("channels", List.of("miniProgram", "crm"));

        Map<String, Object> response = repository.create(MarketingAdminRepository.RecordType.COUPON_BATCH, payload);

        assertThat(String.valueOf(response.get("batchId"))).startsWith("batch_");
        assertThat(response.get("batchId")).isNotEqualTo("manual_batch_id");
    }

    @Test
    void createCouponBatchAcceptsCouponPackageIdentityAsTemplateSource() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_package", "package_1"),
                new LinkedHashMap<>(Map.of(
                        "packageId", "package_1",
                        "packageName", "生日券包"
                ))
        ));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("batchName", "生日券包投放批次");
        payload.put("templateId", "package_1");
        payload.put("batchType", "claim");
        payload.put("stockLimitMode", "finite");
        payload.put("totalStock", 20);
        payload.put("sendNumber", 1);
        payload.put("budgetAmount", 10000);
        payload.put("validityType", "followTemplate");
        payload.put("effectType", "immediate");
        payload.put("startAt", "2026-06-20 10:00");
        payload.put("channels", List.of("miniProgram"));

        Map<String, Object> response = repository.create(MarketingAdminRepository.RecordType.COUPON_BATCH, payload);

        assertThat(String.valueOf(response.get("batchId"))).startsWith("batch_");
        assertThat(response.get("templateId")).isEqualTo("package_1");
        assertThat(response.get("templateTitle")).isEqualTo("生日券包");
        assertThat(response.get("batchType")).isEqualTo("claim");
    }

    @Test
    void copyCouponPackageResetsPackageStateAndItems() throws Exception {
        Map<String, Object> packagePayload = new LinkedHashMap<>();
        packagePayload.put("packageId", "package_1");
        packagePayload.put("packageCode", "package_1");
        packagePayload.put("packageName", "生日券包");
        packagePayload.put("packageStatus", "active");
        packagePayload.put("lockStatus", "batchRelated");
        packagePayload.put("totalStock", 20);
        packagePayload.put("availableStock", 8);
        packagePayload.put("batchCount", 3);
        packagePayload.put("instanceCount", 5);
        packagePayload.put("issuedPackageCount", 5);
        packagePayload.put("linkedBatchIds", List.of("batch_1"));
        packagePayload.put("memberRecords", List.of(Map.of("packageNo", "PKG001")));
        packagePayload.put("riskTags", List.of("需要复核"));
        packagePayload.put("packageItems", List.of(Map.of(
                "itemId", "pkg_item_old",
                "couponTemplateId", "coupon_tpl_1",
                "batchId", "batch_1",
                "quantity", 1
        )));
        installRecordStore(Map.of(
                key("admin_marketing_coupon_package", "package_1"),
                packagePayload
        ));

        Map<String, Object> response = repository.copyCouponPackage("package_1", Map.of(
                "packageName", "生日券包副本"
        ));

        assertThat(response.get("packageId")).isNotEqualTo("package_1");
        assertThat(response.get("packageName")).isEqualTo("生日券包副本");
        assertThat(response.get("packageStatus")).isEqualTo("draft");
        assertThat(response.get("lockStatus")).isEqualTo("editable");
        assertThat(response.get("availableStock")).isEqualTo(20);
        assertThat(response.get("batchCount")).isEqualTo(0);
        assertThat(response.get("instanceCount")).isEqualTo(0);
        assertThat(response.get("issuedPackageCount")).isEqualTo(0);
        assertThat(response.get("linkedBatchIds")).asList().isEmpty();
        assertThat(response.get("memberRecords")).asList().isEmpty();
        assertThat(response.get("riskTags")).asList().isEmpty();
        assertThat(response.get("packageItems")).asList().hasSize(1);
        assertThat(((Map<?, ?>) ((List<?>) response.get("packageItems")).get(0)).get("itemId")).isNotEqualTo("pkg_item_old");
    }

    @Test
    void updateCouponPackageIgnoresSystemIdentityWriteback() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_package", "package_1"),
                new LinkedHashMap<>(Map.of(
                        "packageId", "package_1",
                        "packageCode", "PKG_EXISTING",
                        "packageName", "生日券包",
                        "packageStatus", "draft",
                        "lockStatus", "editable",
                        "packageItems", List.of()
                ))
        ));

        Map<String, Object> response = repository.update(
                MarketingAdminRepository.RecordType.COUPON_PACKAGE,
                "package_1",
                new LinkedHashMap<>(Map.of(
                        "packageId", "package_override",
                        "packageCode", "PKG_OVERRIDE",
                        "packageName", "生日券包升级版"
                ))
        );

        assertThat(response.get("packageId")).isEqualTo("package_1");
        assertThat(response.get("packageCode")).isEqualTo("PKG_EXISTING");
        assertThat(response.get("packageName")).isEqualTo("生日券包升级版");
    }

    @Test
    void operateCouponPackageChangesPackageStatusFlow() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_package", "package_1"),
                new LinkedHashMap<>(Map.of(
                        "packageId", "package_1",
                        "packageName", "生日券包",
                        "packageStatus", "active",
                        "publishStatus", "published",
                        "availableStock", 12,
                        "riskTags", List.of("原始标签")
                ))
        ));

        Map<String, Object> response = repository.operateCouponPackage("package_1", Map.of(
                "operationType", "void",
                "remark", "运营作废"
        ));

        assertThat(response.get("packageStatus")).isEqualTo("voided");
        assertThat(response.get("publishStatus")).isEqualTo("offline");
        assertThat(response.get("availableStock")).isEqualTo(0);
        assertThat(response.get("riskTags")).asList().contains("原始标签", "人工作废");
    }

    @Test
    void legacyCouponPackageOperationPathRoutesPackageNoToPackageInstanceOperation() throws Exception {
        installRecordStore(Map.of());
        OffsetDateTime now = OffsetDateTime.parse("2026-06-24T10:00:00+08:00");
        MarketingAdminMapper.CouponInstanceRow row = new MarketingAdminMapper.CouponInstanceRow(
                "CPN001",
                "MBR-001",
                "顾悠悠",
                "13800138000",
                "coupon_tpl_1",
                "batch_1",
                "task_1",
                "AVAILABLE",
                now.minusDays(1),
                null,
                null,
                now.plusDays(6),
                "PACKAGE_GRANT",
                "mall",
                null,
                null,
                "{\"packageNo\":\"PKG001\",\"packageId\":\"package_1\",\"packageName\":\"生日券包\"}",
                now.minusDays(1),
                now
        );
        when(mapper.findCouponInstancesByPackageNos(List.of("PKG001"))).thenReturn(List.of(row));
        when(mapper.findCouponInstanceByCouponNo("CPN001")).thenReturn(row);
        when(mapper.updateCouponInstanceOperation(
                eq("CPN001"),
                eq("VOIDED"),
                eq("void"),
                eq(List.of("AVAILABLE", "LOCKED", "FROZEN")),
                isNull(),
                anyString(),
                any()
        )).thenReturn(1);
        when(mapper.updatePromotionMemberCouponOperation(
                eq("CPN001"),
                eq("VOIDED"),
                eq("void"),
                isNull(),
                any()
        )).thenReturn(1);

        Map<String, Object> response = repository.operateCouponPackageWithInstanceCompatibility(
                "PKG001",
                Map.of("operationType", "void", "remark", "前端旧路径作废")
        );

        verify(mapper).findRecordByIdentity("admin_marketing_coupon_package", "PKG001");
        verify(mapper).updateCouponInstanceOperation(
                eq("CPN001"),
                eq("VOIDED"),
                eq("void"),
                eq(List.of("AVAILABLE", "LOCKED", "FROZEN")),
                isNull(),
                anyString(),
                any()
        );
        assertThat(response.get("packageNo")).isEqualTo("PKG001");
        assertThat(response.get("packageId")).isEqualTo("package_1");
        assertThat(response.get("couponNos")).asList().containsExactly("CPN001");
    }

    @Test
    void createCouponPackageBatchLinksPackageAndLocksTemplate() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_package", "package_1"),
                new LinkedHashMap<>(Map.of(
                        "packageId", "package_1",
                        "packageName", "生日券包",
                        "packageStatus", "draft",
                        "lockStatus", "editable",
                        "batchCount", 0,
                        "linkedBatchIds", List.of()
                ))
        ));

        Map<String, Object> request = baseCouponPackageBatchPayload();
        request.put("remark", "运营建批");
        Map<String, Object> batch = repository.createCouponPackageBatch("package_1", request);

        assertThat(batch.get("templateId")).isEqualTo("package_1");
        assertThat(batch.get("templateTitle")).isEqualTo("生日券包");
        Map<String, Object> packageView = repository.detail(MarketingAdminRepository.RecordType.COUPON_PACKAGE, "package_1");
        assertThat(packageView.get("packageStatus")).isEqualTo("active");
        assertThat(packageView.get("lockStatus")).isEqualTo("batchRelated");
        assertThat(packageView.get("batchCount")).isEqualTo(1);
        assertThat(packageView.get("linkedBatchIds")).asList().hasSize(1);
    }

    @Test
    void createCouponPackageBatchIgnoresLegacyBatchFields() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_package", "package_1"),
                new LinkedHashMap<>(Map.of(
                        "packageId", "package_1",
                        "packageName", "生日券包",
                        "packageStatus", "draft",
                        "lockStatus", "editable",
                        "batchCount", 0,
                        "linkedBatchIds", List.of()
                ))
        ));

        Map<String, Object> request = baseCouponPackageBatchPayload();
        request.put("templateId", "coupon_tpl_legacy");
        request.put("templateTitle", "旧券模板");
        request.put("couponTemplateId", "coupon_tpl_legacy");
        request.put("batchType", "targeted");
        request.put("externalBatchNo", "EXT-001");
        request.put("packageCode", "legacy_pkg_code");
        request.put("packageStatus", "voided");
        request.put("availableStock", 99);
        request.put("lockedStock", 88);
        request.put("issuedPackageCount", 7);
        request.put("instanceCount", 6);
        request.put("usedBudgetAmount", 500);
        request.put("approvalStatus", "approved");
        request.put("batchStatus", "running");
        request.put("riskLevel", "blocked");
        request.put("thirdPartyBindStatus", "bound");
        request.put("linkedActivityIds", List.of("activity_1"));
        request.put("linkedTaskIds", List.of("task_1"));
        request.put("auditRecords", List.of(Map.of("action", "fake")));
        request.put("totalStock", 12);

        Map<String, Object> batch = repository.createCouponPackageBatch("package_1", request);

        assertThat(batch.get("templateId")).isEqualTo("package_1");
        assertThat(batch.get("templateTitle")).isEqualTo("生日券包");
        assertThat(batch.get("batchType")).isEqualTo("claim");
        assertThat(batch.get("availableStock")).isEqualTo(12);
        assertThat(batch.get("lockedStock")).isEqualTo(0);
        assertThat(batch.get("usedBudgetAmount")).isEqualTo(0);
        assertThat(batch.get("approvalStatus")).isEqualTo("draft");
        assertThat(batch.get("batchStatus")).isEqualTo("draft");
        assertThat(batch.get("riskLevel")).isEqualTo("normal");
        assertThat(batch.get("linkedActivityIds")).asList().isEmpty();
        assertThat(batch.get("linkedTaskIds")).asList().isEmpty();
        assertThat(batch).doesNotContainKeys(
                "couponTemplateId",
                "externalBatchNo",
                "packageCode",
                "packageStatus",
                "issuedPackageCount",
                "instanceCount",
                "thirdPartyBindStatus"
        );
    }

    @Test
    void createCouponPackageBatchRejectsMissingChannels() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_package", "package_1"),
                new LinkedHashMap<>(Map.of(
                        "packageId", "package_1",
                        "packageName", "生日券包",
                        "packageStatus", "draft",
                        "lockStatus", "editable",
                        "batchCount", 0,
                        "linkedBatchIds", List.of()
                ))
        ));

        Map<String, Object> request = baseCouponPackageBatchPayload();
        request.remove("channels");

        assertThatThrownBy(() -> repository.createCouponPackageBatch("package_1", request))
                .isInstanceOf(BizException.class)
                .hasMessage("channels 不能为空")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_COUPON_PACKAGE_BATCH_FIELD_REQUIRED");
    }

    @Test
    void createClaimActivityRejectsCouponPackageGift() throws Exception {
        installRecordStore(Map.of());

        Map<String, Object> payload = baseClaimActivityPayload();
        payload.put("giftItems", List.of(Map.of(
                "giftType", "couponPackage",
                "giftObjectId", "package_1",
                "giftTotalCount", 10,
                "sendNumber", 1
        )));

        assertThatThrownBy(() -> repository.create(
                MarketingAdminRepository.RecordType.CLAIM_ACTIVITY,
                payload
        ))
                .isInstanceOf(BizException.class)
                .hasMessage("券包礼品需要先开放券包批次选择，当前请先使用优惠券批次礼品")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_CLAIM_ACTIVITY_COUPON_PACKAGE_UNSUPPORTED");
    }

    @Test
    void createClaimActivityIgnoresLegacyGiftBatchRuleFields() throws Exception {
        installRecordStore(Map.of());

        Map<String, Object> payload = baseClaimActivityPayload();
        Map<String, Object> legacyGiftItem = new LinkedHashMap<>();
        legacyGiftItem.put("giftType", "coupon");
        legacyGiftItem.put("giftObjectId", "batch_1");
        legacyGiftItem.put("giftTotalCount", 10);
        legacyGiftItem.put("sendNumber", 1);
        legacyGiftItem.put("validityType", "followBatch");
        legacyGiftItem.put("effectType", "immediate");
        legacyGiftItem.put("validDaysAfterIssue", 30);
        legacyGiftItem.put("effectDelayHours", 8);
        legacyGiftItem.put("effectDelayDays", 2);
        legacyGiftItem.put("effectStartAt", "2026-06-20 10:00");
        legacyGiftItem.put("effectEndAt", "2026-06-30 10:00");
        payload.put("giftItems", List.of(legacyGiftItem));

        Map<String, Object> response = repository.create(MarketingAdminRepository.RecordType.CLAIM_ACTIVITY, payload);

        Map<?, ?> giftItem = (Map<?, ?>) ((List<?>) response.get("giftItems")).get(0);
        assertThat(giftItem.containsKey("validityType")).isFalse();
        assertThat(giftItem.containsKey("effectType")).isFalse();
        assertThat(giftItem.containsKey("validDaysAfterIssue")).isFalse();
        assertThat(giftItem.containsKey("effectDelayHours")).isFalse();
        assertThat(giftItem.containsKey("effectDelayDays")).isFalse();
        assertThat(giftItem.containsKey("effectStartAt")).isFalse();
        assertThat(giftItem.containsKey("effectEndAt")).isFalse();
        assertThat(giftItem.get("giftObjectId")).isEqualTo("batch_1");
    }

    @Test
    void createClaimActivityGeneratesCanonicalEntryPath() throws Exception {
        installRecordStore(Map.of());

        Map<String, Object> payload = baseClaimActivityPayload();
        payload.remove("pagePath");
        payload.put("sharePath", "/fake/share/path");

        Map<String, Object> response = repository.create(MarketingAdminRepository.RecordType.CLAIM_ACTIVITY, payload);

        String activityId = String.valueOf(response.get("activityId"));
        assertThat(response.get("activityCode")).isEqualTo(activityId);
        assertThat(response.get("pagePath")).isEqualTo("/pkg-member/pages/coupon-center/index?activityId=" + activityId + "&tab=recommend");
        assertThat(response.get("sharePath")).isEqualTo(response.get("pagePath"));
        assertThat(response.get("scene")).isEqualTo(activityId);
        assertThat(response.get("envVersion")).isEqualTo("release");
        assertThat(response.get("entryStatus")).isEqualTo("generated");
        assertThat(response.get("entryGeneratedAt")).isNotNull();
        assertThat(response.get("miniCodeUrl")).isNull();
    }

    @Test
    void createClaimActivityIgnoresSystemIdentityAndGiftRowIds() throws Exception {
        installRecordStore(Map.of());

        Map<String, Object> payload = baseClaimActivityPayload();
        payload.put("activityId", "manual_activity");
        payload.put("activityCode", "manual_activity_code");
        payload.put("giftItems", List.of(new LinkedHashMap<>(Map.of(
                "giftId", "gift_row_1",
                "giftType", "coupon",
                "giftObjectId", "batch_1",
                "giftTotalCount", 10,
                "sendNumber", 1
        ))));

        Map<String, Object> response = repository.create(MarketingAdminRepository.RecordType.CLAIM_ACTIVITY, payload);

        assertThat(String.valueOf(response.get("activityId"))).startsWith("claim_");
        assertThat(response.get("activityId")).isNotEqualTo("manual_activity");
        assertThat(response.get("activityCode")).isEqualTo(response.get("activityId"));
        Map<?, ?> giftItem = (Map<?, ?>) ((List<?>) response.get("giftItems")).get(0);
        assertThat(giftItem.containsKey("giftId")).isFalse();
    }

    @Test
    void createClaimActivityMarksDetailPlacementEntryNotGeneratedWithoutTargetObject() throws Exception {
        installRecordStore(Map.of());

        Map<String, Object> payload = baseClaimActivityPayload();
        payload.put("placement", "ticketDetail");
        payload.remove("pagePath");

        Map<String, Object> response = repository.create(MarketingAdminRepository.RecordType.CLAIM_ACTIVITY, payload);

        assertThat(response.get("entryStatus")).isEqualTo("notGenerated");
        assertThat(response.containsKey("pagePath")).isFalse();
        assertThat(response.containsKey("sharePath")).isFalse();
        assertThat(response.containsKey("scene")).isFalse();
    }

    @Test
    void publishClaimActivityShouldForcePublishedAndLifecycleStatus() throws Exception {
        Map<String, Object> payload = baseClaimActivityPayload();
        payload.put("activityId", "claim_activity_001");
        payload.put("activityCode", "claim_activity_001");
        payload.put("publishStatus", "draft");
        payload.put("activityStatus", "draft");
        payload.put("startAt", "2026-06-01 00:00:00");
        payload.put("endAt", "2099-06-30 00:00:00");
        installRecordStore(Map.of(
                key("admin_marketing_claim_activity", "claim_activity_001"),
                payload
        ));

        Map<String, Object> response = repository.patchStatus(
                MarketingAdminRepository.RecordType.CLAIM_ACTIVITY,
                "claim_activity_001",
                Map.of("operation", "publish")
        );

        assertThat(response.get("publishStatus")).isEqualTo("published");
        assertThat(response.get("activityStatus")).isEqualTo("running");
    }

    @Test
    void createClaimActivityRejectsMissingPlacement() throws Exception {
        installRecordStore(Map.of());

        Map<String, Object> payload = baseClaimActivityPayload();
        payload.remove("placement");

        assertThatThrownBy(() -> repository.create(MarketingAdminRepository.RecordType.CLAIM_ACTIVITY, payload))
                .isInstanceOf(BizException.class)
                .hasMessage("placement 不能为空")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_CLAIM_ACTIVITY_FIELD_REQUIRED");
    }

    @Test
    void executeLargeIssueTaskRejectsAsyncWorkerFallback() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_issue_task", "task_large"),
                new LinkedHashMap<>(Map.of(
                        "taskId", "task_large",
                        "taskName", "千万会员发券",
                        "issueMode", "IMPORT",
                        "estimatedMembers", 10_000_000,
                        "estimatedCoupons", 10_000_000,
                        "couponTemplateId", "coupon_tpl_1",
                        "batchId", "batch_1",
                        "taskStatus", "waiting",
                        "approvalStatus", "approved"
                ))
        ));
        when(mapper.upsertIssueTask(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), anyString(),
                anyString(), any())).thenReturn(1);

        assertThatThrownBy(() -> repository.patchStatus(
                MarketingAdminRepository.RecordType.ISSUE_TASK,
                "task_large",
                Map.of("operation", "execute")
        ))
                .isInstanceOf(BizException.class)
                .hasMessage("当前版本未启用异步发券 worker，请缩小到小批量同步任务后再执行")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_ISSUE_TASK_ASYNC_WORKER_REQUIRED");

        verify(mapper, never()).insertCouponInstance(anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), any(), any(), anyString(), anyString(), anyString(), any());
        verify(mapper, never()).upsertIssueShard(anyString(), anyInt(), anyString(), anyInt(), anyInt(), anyInt(), any());
        verify(mapper, never()).insertIssueFlowLog(anyString(), eq("task_large"), any(), any(), eq("TASK_READY"),
                eq("READY"), anyString(), anyString(), anyString(), any());
    }

    @Test
    void grantMemberCouponAssetCreatesManualTaskAndCouponInstances() throws Exception {
        installRecordStore(Map.of());
        when(mapper.findMemberProfileByMemberNo("MBR-001"))
                .thenReturn(new MemberProfileRow("MBR-001", "顾悠悠", "13800138000", "wx-user-001"));
        when(mapper.upsertIssueTask(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), anyString(),
                anyString(), any())).thenReturn(1);
        when(mapper.insertCouponInstance(anyString(), anyString(), eq("MBR-001"), eq("coupon_tpl_1"),
                anyString(), eq("AVAILABLE"), any(), any(), anyString(), eq("MANUAL"), anyString(), any())).thenReturn(1);
        when(mapper.insertIssueRecipient(anyString(), anyString(), eq(0), eq("MBR-001"),
                eq("13800138000"), anyString(), eq("coupon_tpl_1"), eq("SUCCESS"), any(),
                anyString(), any())).thenReturn(1);
        when(mapper.insertIssueFlowLog(anyString(), anyString(), anyString(), anyString(), eq("COUPON_ISSUED"),
                eq("SUCCESS"), anyString(), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.upsertMemberStatCouponCount(eq("MBR-001"), eq(1), any())).thenReturn(1);

        Map<String, Object> response = repository.grantMemberCouponAsset("MBR-001", Map.of(
                "couponTemplateId", "coupon_tpl_1",
                "batchId", "batch_1",
                "quantity", 2,
                "operator", "客服"
        ));

        verify(mapper).findMemberProfileByMemberNo("MBR-001");
        verify(mapper, times(2)).insertCouponInstance(anyString(), anyString(), eq("MBR-001"), eq("coupon_tpl_1"),
                anyString(), eq("AVAILABLE"), any(), any(), anyString(), eq("MANUAL"), anyString(), any());
        verify(mapper, times(2)).upsertMemberStatCouponCount(eq("MBR-001"), eq(1), any());
        assertThat(response.get("successCount")).isEqualTo(2);
        assertThat(response.get("memberPhone")).isEqualTo("138****8000");
        assertThat(response.get("couponNos")).asList().hasSize(2);
    }

    @Test
    void grantMemberCouponAssetRejectsMemberWithoutExternalUserId() throws Exception {
        installRecordStore(Map.of());
        when(mapper.findMemberProfileByMemberNo("MBR-001"))
                .thenReturn(new MemberProfileRow("MBR-001", "顾悠悠", "13800138000", null));

        assertThatThrownBy(() -> repository.grantMemberCouponAsset("MBR-001", Map.of(
                "couponTemplateId", "coupon_tpl_1",
                "batchId", "batch_1",
                "quantity", 1
        )))
                .isInstanceOf(Exception.class)
                .hasMessage("目标会员未绑定小程序身份，不能同步小程序券资产")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_MEMBER_EXTERNAL_USER_ID_REQUIRED");

        verify(mapper, never()).insertCouponInstance(anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), any(), any(), anyString(), anyString(), anyString(), any());
        verify(mapper, never()).upsertMemberStatCouponCount(anyString(), anyInt(), any());
    }

    @Test
    void grantMemberCouponAssetIssueItemsDoesNotDoubleCountQuantity() throws Exception {
        installRecordStore(Map.of());
        when(mapper.findMemberProfileByMemberNo("MBR-001"))
                .thenReturn(new MemberProfileRow("MBR-001", "顾悠悠", "13800138000", "wx-user-001"));
        when(mapper.upsertIssueTask(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), anyString(),
                anyString(), any())).thenReturn(1);
        when(mapper.insertCouponInstance(anyString(), anyString(), eq("MBR-001"), eq("coupon_tpl_1"),
                anyString(), eq("AVAILABLE"), any(), any(), anyString(), eq("MANUAL"), anyString(), any())).thenReturn(1);
        when(mapper.insertIssueRecipient(anyString(), anyString(), eq(0), eq("MBR-001"),
                eq("13800138000"), anyString(), eq("coupon_tpl_1"), eq("SUCCESS"), any(),
                anyString(), any())).thenReturn(1);
        when(mapper.insertIssueFlowLog(anyString(), anyString(), anyString(), anyString(), eq("COUPON_ISSUED"),
                eq("SUCCESS"), anyString(), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.upsertMemberStatCouponCount(eq("MBR-001"), eq(1), any())).thenReturn(1);

        Map<String, Object> response = repository.grantMemberCouponAsset("MBR-001", Map.of(
                "couponTemplateId", "coupon_tpl_1",
                "batchId", "batch_1",
                "sendNumber", 2,
                "issueItems", List.of(Map.of(
                        "itemType", "coupon",
                        "couponTemplateId", "coupon_tpl_1",
                        "couponBatchId", "batch_1",
                        "sendNumber", 2
                ))
        ));

        verify(mapper, times(2)).insertCouponInstance(anyString(), anyString(), eq("MBR-001"), eq("coupon_tpl_1"),
                anyString(), eq("AVAILABLE"), any(), any(), anyString(), eq("MANUAL"), anyString(), any());
        verify(mapper, times(2)).upsertMemberStatCouponCount(eq("MBR-001"), eq(1), any());
        assertThat(response.get("successCount")).isEqualTo(2);
        assertThat(response.get("couponNos")).asList().hasSize(2);
    }

    @Test
    void grantPackageRejectsMemberWithoutExternalUserId() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_package", "package_1"),
                new LinkedHashMap<>(Map.of(
                        "packageId", "package_1",
                        "packageName", "生日券包",
                        "packageStockMode", "finite",
                        "availableStock", 10,
                        "issuedPackageCount", 0,
                        "instanceCount", 0,
                        "packageItems", List.of(Map.of(
                                "couponTemplateId", "coupon_tpl_1",
                                "batchId", "batch_1",
                                "quantity", 1
                        ))
                ))
        ));
        when(mapper.findMemberProfileByPhone("13800138000"))
                .thenReturn(new MemberProfileRow("MBR-001", "顾悠悠", "13800138000", null));

        assertThatThrownBy(() -> repository.grantPackage("package_1", Map.of(
                "mobile", "13800138000",
                "sendNumber", 1
        )))
                .isInstanceOf(Exception.class)
                .hasMessage("目标会员未绑定小程序身份，不能同步小程序券资产")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_MEMBER_EXTERNAL_USER_ID_REQUIRED");

        verify(mapper, never()).insertCouponInstance(anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), any(), any(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void executeSmallIssueTaskMarksRecipientFailedWhenExternalUserIdMissing() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_issue_task", "task_single"),
                new LinkedHashMap<>(Map.of(
                        "taskId", "task_single",
                        "taskName", "单会员发券",
                        "issueMode", "SINGLE",
                        "couponTemplateId", "coupon_tpl_1",
                        "batchId", "batch_1",
                        "mobile", "13800138000",
                        "taskStatus", "waiting",
                        "approvalStatus", "approved"
                ))
        ));
        when(mapper.upsertIssueTask(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), anyString(),
                anyString(), any())).thenReturn(1);
        when(mapper.findMemberProfilesByPhones(List.of("13800138000")))
                .thenReturn(List.of(new MemberProfileRow("MBR-001", "顾悠悠", "13800138000", null)));
        when(mapper.insertIssueRecipient(anyString(), eq("task_single"), eq(0), eq("MBR-001"),
                eq("13800138000"), any(), eq("coupon_tpl_1"), eq("FAILED"), anyString(),
                anyString(), any())).thenReturn(1);
        when(mapper.insertIssueFlowLog(anyString(), eq("task_single"), anyString(), any(), eq("COUPON_SKIPPED"),
                eq("FAILED"), anyString(), anyString(), anyString(), any())).thenReturn(1);

        Map<String, Object> response = repository.patchStatus(
                MarketingAdminRepository.RecordType.ISSUE_TASK,
                "task_single",
                Map.of("operation", "execute")
        );

        assertThat(response.get("taskStatus")).isEqualTo("partiallyCompleted");
        assertThat(response.get("syncStatus")).isEqualTo("PARTIALLY_COMPLETED");
        assertThat(response.get("successCount")).isEqualTo(0);
        assertThat(response.get("failCount")).isEqualTo(1);
        verify(mapper, never()).insertCouponInstance(anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), any(), any(), anyString(), anyString(), anyString(), any());
        verify(mapper).insertIssueRecipient(anyString(), eq("task_single"), eq(0), eq("MBR-001"),
                eq("13800138000"), any(), eq("coupon_tpl_1"), eq("FAILED"), anyString(),
                anyString(), any());
    }

    @Test
    void executeSmallIssueTaskAcceptsTargetMobileAsRecipientSource() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_issue_task", "task_target_mobile"),
                new LinkedHashMap<>(Map.of(
                        "taskId", "task_target_mobile",
                        "taskName", "单会员发券",
                        "issueMode", "SINGLE",
                        "couponTemplateId", "coupon_tpl_1",
                        "batchId", "batch_1",
                        "targetMobile", "13800138000",
                        "taskStatus", "waiting",
                        "approvalStatus", "approved"
                ))
        ));
        when(mapper.upsertIssueTask(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), anyString(),
                anyString(), any())).thenReturn(1);
        when(mapper.findMemberProfilesByPhones(List.of("13800138000")))
                .thenReturn(List.of(new MemberProfileRow("MBR-001", "顾悠悠", "13800138000", "wx-user-001")));
        when(mapper.insertCouponInstance(anyString(), anyString(), eq("MBR-001"), eq("coupon_tpl_1"),
                anyString(), eq("AVAILABLE"), any(), any(), anyString(), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.insertIssueRecipient(anyString(), eq("task_target_mobile"), eq(0), eq("MBR-001"),
                eq("13800138000"), anyString(), eq("coupon_tpl_1"), eq("SUCCESS"), any(),
                anyString(), any())).thenReturn(1);
        when(mapper.insertIssueFlowLog(anyString(), eq("task_target_mobile"), anyString(), anyString(), eq("COUPON_ISSUED"),
                eq("SUCCESS"), anyString(), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.upsertMemberStatCouponCount(eq("MBR-001"), eq(1), any())).thenReturn(1);

        Map<String, Object> response = repository.patchStatus(
                MarketingAdminRepository.RecordType.ISSUE_TASK,
                "task_target_mobile",
                Map.of("operation", "execute")
        );

        assertThat(response.get("taskStatus")).isEqualTo("completed");
        assertThat(response.get("syncStatus")).isEqualTo("COMPLETED");
        assertThat(response.get("successCount")).isEqualTo(1);
        assertThat(response.get("failCount")).isEqualTo(0);
        verify(mapper).findMemberProfilesByPhones(List.of("13800138000"));
        verify(mapper).insertCouponInstance(anyString(), anyString(), eq("MBR-001"), eq("coupon_tpl_1"),
                anyString(), eq("AVAILABLE"), any(), any(), anyString(), anyString(), anyString(), any());
        verify(mapper).upsertMemberStatCouponCount(eq("MBR-001"), eq(1), any());
    }

    @Test
    void createIssueTaskDropsManagedSingleMemberFields() throws Exception {
        installRecordStore(Map.of());
        when(mapper.upsertIssueTask(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), anyString(),
                anyString(), any())).thenReturn(1);

        Map<String, Object> response = repository.create(
                MarketingAdminRepository.RecordType.ISSUE_TASK,
                new LinkedHashMap<>(baseIssueTaskPayload(Map.of(
                        "targetMemberNo", "MBR-001",
                        "targetMemberName", "顾悠悠",
                        "memberVerifyStatus", "matched",
                        "importFileName", "legacy-import.xlsx",
                        "memberFileList", List.of(Map.of("name", "legacy-import.xlsx"))
                )))
        );

        assertThat(String.valueOf(response.get("targetMobile"))).contains("138").contains("8000");
        assertThat(response).doesNotContainKeys(
                "targetMemberNo",
                "targetMemberName",
                "memberVerifyStatus",
                "importFileName",
                "memberFileList"
        );
        assertThat(response.get("approvalStatus")).isEqualTo("draft");
        assertThat(response.get("taskStatus")).isEqualTo("waiting");
    }

    @Test
    void createIssueTaskAcceptsCouponIssueItemsAndDerivesLegacyFields() throws Exception {
        installRecordStore(Map.of());
        when(mapper.upsertIssueTask(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), anyString(),
                anyString(), any())).thenReturn(1);

        Map<String, Object> response = repository.create(
                MarketingAdminRepository.RecordType.ISSUE_TASK,
                new LinkedHashMap<>(baseIssueTaskPayload(Map.of()))
        );

        assertThat(response.get("couponTemplateId")).isEqualTo("coupon_tpl_1");
        assertThat(response.get("batchId")).isEqualTo("batch_1");
        assertThat(response.get("estimatedCoupons")).isEqualTo(2);
        assertThat(response.get("issueItems")).asList().hasSize(1);
    }

    @Test
    void createIssueTaskRejectsCouponPackageIssueItems() {
        Map<String, Object> payload = baseIssueTaskPayload(Map.of());
        payload.put("issueItems", List.of(Map.of(
                "itemType", "couponPackage",
                "couponPackageId", "package_1",
                "packageBatchId", "package_batch_1"
        )));

        assertThatThrownBy(() -> repository.create(
                MarketingAdminRepository.RecordType.ISSUE_TASK,
                new LinkedHashMap<>(payload)
        ))
                .isInstanceOf(BizException.class)
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED");
    }

    @Test
    void createIssueTaskRejectsMissingRelateChannel() {
        Map<String, Object> payload = baseIssueTaskPayload(Map.of());
        payload.remove("relateChannel");

        assertThatThrownBy(() -> repository.create(
                MarketingAdminRepository.RecordType.ISSUE_TASK,
                new LinkedHashMap<>(payload)
        ))
                .isInstanceOf(BizException.class)
                .hasMessage("relateChannel 不能为空")
                .extracting("code")
                .isEqualTo("ADMIN_MARKETING_ISSUE_TASK_FIELD_REQUIRED");
    }

    @Test
    void executeIssueTaskExpandsMissingRecipientsByIssueItems() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_issue_task", "task_issue_items"),
                new LinkedHashMap<>(Map.of(
                        "taskId", "task_issue_items",
                        "taskName", "定向发券",
                        "issueMode", "SINGLE",
                        "targetMobile", "13800138000",
                        "taskStatus", "waiting",
                        "approvalStatus", "approved",
                        "issueItems", List.of(
                                Map.of(
                                        "itemType", "coupon",
                                        "couponTemplateId", "coupon_tpl_1",
                                        "couponBatchId", "batch_1",
                                        "sendNumber", 2
                                ),
                                Map.of(
                                        "itemType", "coupon",
                                        "couponTemplateId", "coupon_tpl_2",
                                        "couponBatchId", "batch_2",
                                        "sendNumber", 1
                                )
                        )
                ))
        ));
        when(mapper.upsertIssueTask(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), anyString(),
                anyString(), any())).thenReturn(1);
        when(mapper.findMemberProfilesByPhones(List.of("13800138000"))).thenReturn(List.of());
        when(mapper.insertIssueRecipient(anyString(), eq("task_issue_items"), eq(0), isNull(),
                eq("13800138000"), isNull(), anyString(), eq("FAILED"), anyString(),
                anyString(), any())).thenReturn(1);
        when(mapper.insertIssueFlowLog(anyString(), eq("task_issue_items"), anyString(), isNull(), eq("COUPON_ISSUE_FAILED"),
                eq("FAILED"), anyString(), anyString(), anyString(), any())).thenReturn(1);

        Map<String, Object> response = repository.patchStatus(
                MarketingAdminRepository.RecordType.ISSUE_TASK,
                "task_issue_items",
                Map.of("operation", "execute")
        );

        assertThat(response.get("taskStatus")).isEqualTo("partiallyCompleted");
        assertThat(response.get("syncStatus")).isEqualTo("PARTIALLY_COMPLETED");
        assertThat(response.get("successCount")).isEqualTo(0);
        assertThat(response.get("failCount")).isEqualTo(3);
        verify(mapper, times(3)).insertIssueRecipient(anyString(), eq("task_issue_items"), eq(0), isNull(),
                eq("13800138000"), isNull(), anyString(), eq("FAILED"), anyString(),
                anyString(), any());
        ArgumentCaptor<String> couponTemplateCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper, times(3)).insertIssueRecipient(anyString(), eq("task_issue_items"), eq(0), isNull(),
                eq("13800138000"), isNull(), couponTemplateCaptor.capture(), eq("FAILED"), anyString(),
                anyString(), any());
        assertThat(couponTemplateCaptor.getAllValues())
                .containsExactlyInAnyOrder("coupon_tpl_1", "coupon_tpl_1", "coupon_tpl_2");
    }

    @Test
    void createIssueTaskIgnoresManualTaskIdentity() throws Exception {
        installRecordStore(Map.of());
        when(mapper.upsertIssueTask(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), anyString(),
                anyString(), any())).thenReturn(1);

        Map<String, Object> response = repository.create(
                MarketingAdminRepository.RecordType.ISSUE_TASK,
                baseIssueTaskPayload(Map.of("taskId", "manual_task"))
        );

        assertThat(String.valueOf(response.get("taskId"))).startsWith("task_");
        assertThat(response.get("taskId")).isNotEqualTo("manual_task");
    }

    @Test
    void executeIssueTaskDerivesRealTemplateIdentityFromBatch() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_issue_task", "task_batch_only"),
                new LinkedHashMap<>(Map.of(
                        "taskId", "task_batch_only",
                        "taskName", "批次发券",
                        "issueMode", "SINGLE",
                        "targetMobile", "13800138000",
                        "batchId", "batch_real_1",
                        "taskStatus", "waiting",
                        "approvalStatus", "approved",
                        "issueItems", List.of(
                                Map.of(
                                        "itemType", "coupon",
                                        "couponBatchId", "batch_real_1",
                                        "sendNumber", 1
                                )
                        )
                )),
                key("admin_marketing_coupon_batch", "batch_real_1"),
                new LinkedHashMap<>(Map.of(
                        "batchId", "batch_real_1",
                        "batchName", "618 发券批次",
                        "templateId", "coupon_tpl_real_1",
                        "templateTitle", "618 满减券"
                )),
                key("admin_marketing_coupon_template", "coupon_tpl_real_1"),
                new LinkedHashMap<>(Map.of(
                        "couponTemplateId", "coupon_tpl_real_1",
                        "title", "618 满减券",
                        "couponCode", "coupon_tpl_real_1"
                ))
        ));
        when(mapper.upsertIssueTask(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), anyString(),
                anyString(), any())).thenReturn(1);
        when(mapper.findMemberProfilesByPhones(List.of("13800138000")))
                .thenReturn(List.of(new MemberProfileRow("MBR-001", "顾悠悠", "13800138000", "wx-user-001")));
        when(mapper.insertCouponInstance(anyString(), anyString(), eq("MBR-001"), eq("coupon_tpl_real_1"),
                eq("task_batch_only"), eq("AVAILABLE"), any(), any(), anyString(), eq("ISSUE_TASK"), anyString(), any())).thenReturn(1);
        when(mapper.insertIssueRecipient(anyString(), eq("task_batch_only"), eq(0), eq("MBR-001"),
                eq("13800138000"), anyString(), eq("coupon_tpl_real_1"), eq("SUCCESS"), isNull(),
                anyString(), any())).thenReturn(1);
        when(mapper.insertIssueFlowLog(anyString(), eq("task_batch_only"), anyString(), anyString(), eq("COUPON_ISSUED"),
                eq("SUCCESS"), anyString(), anyString(), anyString(), any())).thenReturn(1);

        repository.patchStatus(
                MarketingAdminRepository.RecordType.ISSUE_TASK,
                "task_batch_only",
                Map.of("operation", "execute")
        );

        ArgumentCaptor<String> instancePayloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertCouponInstance(anyString(), anyString(), eq("MBR-001"), eq("coupon_tpl_real_1"),
                eq("task_batch_only"), eq("AVAILABLE"), any(), any(), anyString(), eq("ISSUE_TASK"), instancePayloadCaptor.capture(), any());
        Map<String, Object> payload = objectMapper.readValue(instancePayloadCaptor.getValue(), MAP_TYPE);
        assertThat(payload.get("couponTemplateId")).isEqualTo("coupon_tpl_real_1");
        assertThat(payload.get("couponTemplateName")).isEqualTo("618 满减券");
        assertThat(payload.get("batchId")).isEqualTo("batch_real_1");
        assertThat(payload.get("batchTitle")).isEqualTo("618 发券批次");
        verify(mapper).upsertPromotionMemberCoupon(anyString(), eq("coupon_tpl_real_1"), eq("wx-user-001"),
                anyString(), eq("AVAILABLE"), any(), eq("task"), anyString(), isNull(), any());
    }

    @Test
    void operateCouponInstanceBackfillsMissingPromotionCouponBeforeUpdatingStatus() {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-20T10:00:00+08:00");
        MarketingAdminMapper.CouponInstanceRow row = new MarketingAdminMapper.CouponInstanceRow(
                "CPN001",
                "MBR-001",
                "顾悠悠",
                "13800138000",
                "coupon_tpl_1",
                "batch_1",
                "task_1",
                "AVAILABLE",
                now.minusDays(2),
                null,
                null,
                now.plusDays(10),
                "MANUAL",
                "mall",
                null,
                null,
                "{\"source\":\"MANUAL\",\"sourceName\":\"后台会员发券\",\"packageNo\":\"PKG001\"}",
                now.minusDays(2),
                now.minusHours(1)
        );
        when(mapper.findCouponInstanceByCouponNo("CPN001")).thenReturn(row);
        when(mapper.updateCouponInstanceOperation(
                eq("CPN001"),
                eq("FROZEN"),
                eq("freeze"),
                eq(List.of("AVAILABLE", "LOCKED")),
                isNull(),
                anyString(),
                any()
        )).thenReturn(1);
        when(mapper.updatePromotionMemberCouponOperation(
                eq("CPN001"),
                eq("FROZEN"),
                eq("freeze"),
                isNull(),
                any()
        )).thenReturn(0, 1);
        when(mapper.findMemberProfileByMemberNo("MBR-001"))
                .thenReturn(new MemberProfileRow("MBR-001", "顾悠悠", "13800138000", "wx-user-001"));
        when(mapper.upsertPromotionMemberCoupon(
                eq("CPN001"),
                eq("coupon_tpl_1"),
                eq("wx-user-001"),
                eq("MALL"),
                eq("AVAILABLE"),
                eq(now.plusDays(10)),
                eq("manual"),
                eq("后台会员发券"),
                eq("PKG001"),
                any()
        )).thenReturn(1);

        repository.operateCouponInstance("CPN001", Map.of("operationType", "freeze"));

        verify(mapper, times(2)).updatePromotionMemberCouponOperation(
                eq("CPN001"),
                eq("FROZEN"),
                eq("freeze"),
                isNull(),
                any()
        );
        verify(mapper).findMemberProfileByMemberNo("MBR-001");
        verify(mapper).upsertPromotionMemberCoupon(
                eq("CPN001"),
                eq("coupon_tpl_1"),
                eq("wx-user-001"),
                eq("MALL"),
                eq("AVAILABLE"),
                eq(now.plusDays(10)),
                eq("manual"),
                eq("后台会员发券"),
                eq("PKG001"),
                any()
        );
    }

    @Test
    void createCouponTemplateSyncsPromotionTargetIdsStackingPolicyAndDiscountFields() throws Exception {
        installRecordStore(Map.of());
        when(mapper.upsertPromotionCouponTemplate(
                anyString(), anyString(), anyString(), anyString(), anyString(),
                anyLong(), anyLong(), any(), any(), anyString(), any(), anyString(), any(), anyString(),
                anyString(), anyString(), anyBoolean(), any(), any(), any(), any(), any(), any(), anyString(), anyString(), any(),
                any(), any(), any(), any()
        )).thenReturn(1);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("couponTemplateId", "coupon_tpl_item");
        payload.put("couponCode", "COUPON_ITEM");
        payload.put("title", "指定商品券");
        payload.put("couponType", "discount");
        payload.put("amount", 0);
        payload.put("thresholdAmount", 6800);
        payload.put("discountRate", 8.5);
        payload.put("discountUpperAmount", 18000);
        payload.put("applicableBusinessTypes", List.of("mall"));
        payload.put("applicableObjectIds", List.of("mall_spu_001", "mall_spu_001", "ticket_family_day_2026"));
        payload.put("refundReturnPolicy", "partialReturn");
        payload.put("stackingPolicyId", "mutex_default");
        payload.put("publishStatus", "published");
        payload.put("effectiveAt", "2026-06-19 10:00:00");
        payload.put("expiredAt", "2026-12-31 23:59:59");

        Map<String, Object> response = repository.create(
                MarketingAdminRepository.RecordType.COUPON_TEMPLATE,
                payload
        );
        String generatedTemplateId = String.valueOf(response.get("couponTemplateId"));
        assertThat(generatedTemplateId).matches("^5\\d{15}$");

        ArgumentCaptor<String> targetScopeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> targetIdsCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> refundReturnPolicyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> mutualGroupCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<BigDecimal> discountPercentCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<Long> maxDiscountCentCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<String> validityTypeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Integer> validDaysAfterClaimCaptor = ArgumentCaptor.forClass(Integer.class);
        verify(mapper).upsertPromotionCouponTemplate(
                eq(generatedTemplateId),
                eq("指定商品券"),
                eq("MALL"),
                eq("PERCENT"),
                eq("ENABLED"),
                eq(6800L),
                eq(0L),
                discountPercentCaptor.capture(),
                maxDiscountCentCaptor.capture(),
                validityTypeCaptor.capture(),
                validDaysAfterClaimCaptor.capture(),
                targetScopeCaptor.capture(),
                targetIdsCaptor.capture(),
                refundReturnPolicyCaptor.capture(),
                mutualGroupCaptor.capture(),
                eq("STACKABLE"),
                eq(true),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                anyString(),
                anyString(),
                any(),
                any(),
                any(),
                any(),
                any()
        );
        assertThat(targetScopeCaptor.getValue()).isEqualTo("ITEM");
        assertThat(targetIdsCaptor.getValue()).isEqualTo("[\"mall_spu_001\",\"ticket_family_day_2026\"]");
        assertThat(refundReturnPolicyCaptor.getValue()).isEqualTo("PARTIAL_RETURN");
        assertThat(mutualGroupCaptor.getValue()).isEqualTo("mutex_default");
        assertThat(discountPercentCaptor.getValue()).isEqualByComparingTo("85.00");
        assertThat(maxDiscountCentCaptor.getValue()).isEqualTo(18000L);
        assertThat(validityTypeCaptor.getValue()).isEqualTo("FIXED");
        assertThat(validDaysAfterClaimCaptor.getValue()).isNull();
    }

    @Test
    void createCouponTemplateDropsIssueRuleStatusInput() throws Exception {
        installRecordStore(Map.of());
        when(mapper.upsertPromotionCouponTemplate(
                anyString(), anyString(), anyString(), anyString(), anyString(),
                anyLong(), anyLong(), any(), any(), anyString(), any(), anyString(), any(), anyString(),
                anyString(), anyString(), anyBoolean(), any(), any(), any(), any(), any(), any(), anyString(), anyString(), any(),
                any(), any(), any(), any()
        )).thenReturn(1);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("couponTemplateId", "coupon_tpl_issue_rule_status");
        payload.put("title", "规则状态收口券");
        payload.put("couponType", "amount");
        payload.put("amount", 1200);
        payload.put("thresholdAmount", 5000);
        payload.put("publishStatus", "published");
        payload.put("applicableBusinessTypes", List.of("mall"));
        payload.put("issueRules", List.of(
                new LinkedHashMap<>(Map.of(
                        "issueType", "manual",
                        "status", "published",
                        "claimLimitPerMember", 1
                )),
                new LinkedHashMap<>(Map.of(
                        "issueType", "points",
                        "status", "draft",
                        "pointsCost", 99
                ))
        ));

        Map<String, Object> response = repository.create(
                MarketingAdminRepository.RecordType.COUPON_TEMPLATE,
                payload
        );

        List<?> issueRules = (List<?>) response.get("issueRules");
        assertThat(issueRules).hasSize(2);
        assertThat(((Map<?, ?>) issueRules.get(0)).containsKey("status")).isFalse();
        assertThat(((Map<?, ?>) issueRules.get(1)).containsKey("status")).isFalse();
    }

    @Test
    void createPromotionDiscountActivityAllowsDiningScene() throws Exception {
        installRecordStore(Map.of());

        Map<String, Object> response = repository.create(
                MarketingAdminRepository.RecordType.PROMOTION_DISCOUNT_ACTIVITY,
                new LinkedHashMap<>(Map.of(
                        "activityId", "discount_dining_member_level",
                        "activityName", "餐饮会员权益折扣",
                        "promotionType", "MEMBER_LEVEL_DISCOUNT",
                        "scenes", List.of("DINING"),
                        "startAt", "2026-07-01 00:00:00",
                        "endAt", "2036-07-01 23:59:59",
                        "memberLevelRules", List.of(
                                Map.of("memberLevel", "L1", "memberLevelCode", "L1", "discountPercent", 95)
                        )
                ))
        );

        assertThat(response.get("scenes")).isEqualTo(List.of("DINING"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rules = (List<Map<String, Object>>) response.get("memberLevelRules");
        assertThat(rules).hasSize(1);
        assertThat(rules.get(0).get("memberLevelName")).isEqualTo("初级会员");
        assertThat(response.get("memberLevelDisplays")).isEqualTo(List.of("初级会员"));
    }

    @Test
    void createPublishedMemberLevelDiscountSyncsChineseActivityName() throws Exception {
        installRecordStore(Map.of());
        when(mapper.upsertPromotionActivity(
                anyString(), anyString(), anyString(), anyString(), any(),
                anyString(), anyInt(), anyString(), anyString(), anyBoolean(), anyString(),
                anyLong(), anyLong(), any(), any(), anyString(), anyString(), anyString(), anyString(),
                any(), any(), any(), any(), any(), anyString(), any()
        )).thenReturn(1);

        repository.create(
                MarketingAdminRepository.RecordType.PROMOTION_DISCOUNT_ACTIVITY,
                new LinkedHashMap<>(Map.of(
                        "activityName", "会员权益-酒店折扣",
                        "promotionType", "MEMBER_LEVEL_DISCOUNT",
                        "scenes", List.of("HOTEL"),
                        "publishStatus", "published",
                        "startAt", "2026-07-01 00:00:00",
                        "endAt", "2036-07-01 23:59:59",
                        "memberLevelRules", List.of(
                                Map.of("memberLevel", "L3", "memberLevelCode", "L3", "discountPercent", 88)
                        )
                ))
        );

        ArgumentCaptor<String> activityNameCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).upsertPromotionActivity(
                anyString(),
                eq("HOTEL"),
                eq("MEMBER_DISCOUNT"),
                activityNameCaptor.capture(),
                any(),
                anyString(),
                anyInt(),
                anyString(),
                anyString(),
                anyBoolean(),
                anyString(),
                anyLong(),
                anyLong(),
                any(),
                any(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                any(),
                any(),
                any(),
                any(),
                any(),
                anyString(),
                any()
        );
        assertThat(activityNameCaptor.getValue()).isEqualTo("会员权益-酒店折扣-高级会员");
    }

    @Test
    void updateCouponTemplateIgnoresSystemIdentityWriteback() throws Exception {
        installRecordStore(Map.of(
                key("admin_marketing_coupon_template", "coupon_tpl_existing"),
                new LinkedHashMap<>(Map.of(
                        "couponTemplateId", "coupon_tpl_existing",
                        "couponCode", "COUPON_EXISTING",
                        "title", "老模板",
                        "couponType", "amount",
                        "amount", 1000,
                        "thresholdAmount", 5000,
                        "applicableBusinessTypes", List.of("mall")
                ))
        ));
        when(mapper.upsertPromotionCouponTemplate(
                anyString(), anyString(), anyString(), anyString(), anyString(),
                anyLong(), anyLong(), any(), any(), anyString(), any(), anyString(), any(), anyString(),
                anyString(), anyString(), anyBoolean(), any(), any(), any(), any(), any(), any(), anyString(), anyString(), any(),
                any(), any(), any(), any()
        )).thenReturn(1);

        Map<String, Object> response = repository.update(
                MarketingAdminRepository.RecordType.COUPON_TEMPLATE,
                "coupon_tpl_existing",
                new LinkedHashMap<>(Map.of(
                        "couponTemplateId", "coupon_tpl_override",
                        "couponCode", "COUPON_OVERRIDE",
                        "title", "新模板名"
                ))
        );

        assertThat(response.get("couponTemplateId")).isEqualTo("coupon_tpl_existing");
        assertThat(response.get("couponCode")).isEqualTo("COUPON_EXISTING");
        assertThat(response.get("title")).isEqualTo("新模板名");
    }

    @Test
    void createCouponTemplateWithMultipleBusinessTypesSyncsAllSceneType() throws Exception {
        installRecordStore(Map.of());
        when(mapper.upsertPromotionCouponTemplate(
                anyString(), anyString(), anyString(), anyString(), anyString(),
                anyLong(), anyLong(), any(), any(), anyString(), any(), anyString(), any(), anyString(),
                anyString(), anyString(), anyBoolean(), any(), any(), any(), any(), any(), any(), anyString(), anyString(), any(),
                any(), any(), any(), any()
        )).thenReturn(1);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("couponTemplateId", "coupon_tpl_multi_scene");
        payload.put("title", "多业态通用券");
        payload.put("couponType", "amount");
        payload.put("amount", 1200);
        payload.put("thresholdAmount", 5000);
        payload.put("applicableBusinessTypes", List.of("mall", "ticket"));
        payload.put("publishStatus", "published");
        payload.put("effectiveAt", "2026-06-19 10:00:00");
        payload.put("expiredAt", "2026-12-31 23:59:59");

        Map<String, Object> response = repository.create(
                MarketingAdminRepository.RecordType.COUPON_TEMPLATE,
                payload
        );
        String generatedTemplateId = String.valueOf(response.get("couponTemplateId"));

        verify(mapper).upsertPromotionCouponTemplate(
                eq(generatedTemplateId),
                eq("多业态通用券"),
                eq("ALL"),
                eq("AMOUNT"),
                eq("ENABLED"),
                eq(5000L),
                eq(1200L),
                any(),
                any(),
                eq("FIXED"),
                isNull(),
                eq("ORDER"),
                isNull(),
                eq("MANUAL_REVIEW"),
                any(),
                eq("STACKABLE"),
                eq(true),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                anyString(),
                anyString(),
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }

    @Test
    void createCouponTemplateWithAfterClaimValiditySyncsRelativeValidityFields() throws Exception {
        installRecordStore(Map.of());
        when(mapper.upsertPromotionCouponTemplate(
                anyString(), anyString(), anyString(), anyString(), anyString(),
                anyLong(), anyLong(), any(), any(), anyString(), any(), anyString(), any(), anyString(),
                anyString(), anyString(), anyBoolean(), any(), any(), any(), any(), any(), any(), anyString(), anyString(), any(),
                any(), any(), any(), any()
        )).thenReturn(1);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("couponTemplateId", "coupon_tpl_after_claim");
        payload.put("title", "领取后七天有效券");
        payload.put("couponType", "amount");
        payload.put("amount", 1500);
        payload.put("thresholdAmount", 6800);
        payload.put("validityType", "afterClaim");
        payload.put("validDaysAfterClaim", 7);
        payload.put("applicableBusinessTypes", List.of("mall"));
        payload.put("publishStatus", "published");
        payload.put("effectiveAt", "2026-06-19 10:00:00");
        payload.put("expiredAt", "2026-12-31 23:59:59");

        Map<String, Object> response = repository.create(
                MarketingAdminRepository.RecordType.COUPON_TEMPLATE,
                payload
        );
        String generatedTemplateId = String.valueOf(response.get("couponTemplateId"));

        verify(mapper).upsertPromotionCouponTemplate(
                eq(generatedTemplateId),
                eq("领取后七天有效券"),
                eq("MALL"),
                eq("AMOUNT"),
                eq("ENABLED"),
                eq(6800L),
                eq(1500L),
                any(),
                any(),
                eq("AFTER_CLAIM"),
                eq(7),
                eq("ORDER"),
                isNull(),
                eq("MANUAL_REVIEW"),
                any(),
                eq("STACKABLE"),
                eq(true),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                anyString(),
                anyString(),
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }

    @Test
    void createCouponInstanceExportPersistsQueuedTaskWithRealCount() {
        when(mapper.countCouponInstances(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(12L);

        Map<String, Object> response = repository.createCouponInstanceExport(Map.of(
                "filters", Map.of(
                        "couponStatus", "available",
                        "businessType", "ticket"
                ),
                "exportFormat", "csv",
                "columns", List.of(Map.of("dataIndex", "couponNo"))
        ));

        ArgumentCaptor<String> filtersCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertCouponInstanceExportTask(
                anyString(),
                anyString(),
                eq("csv"),
                eq("queued"),
                eq(12L),
                filtersCaptor.capture(),
                anyString(),
                eq("当前用户"),
                any()
        );
        assertThat(response.get("status")).isEqualTo("queued");
        assertThat(response.get("totalCount")).isEqualTo(12L);
        assertThat(filtersCaptor.getValue()).contains("couponStatus", "available", "businessType", "ticket");
    }

    @Test
    void couponInstanceExportUsesChineseHeadersAndDisplayStatuses() {
        OffsetDateTime now = OffsetDateTime.parse("2026-08-07T16:00:00+08:00");
        MarketingAdminMapper.CouponInstanceRow usedCoupon = new MarketingAdminMapper.CouponInstanceRow(
                "6260807230017360",
                "1260807230017346",
                "凯蒂会员",
                "13800138000",
                "5260622050000269",
                "batch_default",
                null,
                "USED",
                now.minusDays(3),
                now.minusHours(2),
                now.minusHours(1),
                now.plusDays(30),
                "claimActivity",
                "MALL",
                "MAL202608070001",
                "MAL202608070001",
                "{\"couponTemplateName\":\"乐园满减券\"}",
                now.minusDays(3),
                now
        );
        when(mapper.countCouponInstances(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(1L);
        when(mapper.findCouponInstances(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), anyInt()
        )).thenReturn(List.of(usedCoupon));
        when(exportStorage.writeCsv(anyString(), anyString(), anyString()))
                .thenReturn(new AdminExportFileStorage.StoredExport(
                        "exports/marketing-coupon-exports/coupon-instances.csv",
                        "/tmp/coupon-instances.csv",
                        "/ng/exports/marketing-coupon-exports/coupon-instances.csv",
                        256L
                ));

        repository.createCouponInstanceExport(Map.of(
                "exportFormat", "csv",
                "columns", List.of(
                        Map.of("dataIndex", "couponNo"),
                        Map.of("dataIndex", "memberNo"),
                        Map.of("dataIndex", "couponTemplateId"),
                        Map.of("dataIndex", "batchId"),
                        Map.of("dataIndex", "couponStatus"),
                        Map.of("dataIndex", "orderNo"),
                        Map.of("dataIndex", "businessType"),
                        Map.of("dataIndex", "redeemedAt")
                )
        ));

        ArgumentCaptor<Runnable> taskCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(exportTaskDispatcher).dispatchAfterCommit(anyString(), taskCaptor.capture());
        taskCaptor.getValue().run();

        ArgumentCaptor<String> csvCaptor = ArgumentCaptor.forClass(String.class);
        verify(exportStorage).writeCsv(anyString(), anyString(), csvCaptor.capture());
        assertThat(csvCaptor.getValue())
                .startsWith("\uFEFF\"券实例编号\",\"会员编号\",\"优惠券模板编号\",\"发放批次\",\"券状态\",\"关联订单号\",\"业务类型\",\"核销时间\"")
                .contains("\"核销时间\",\"券名\",\"用户手机号\",\"用户昵称\",\"领取时间\"")
                .contains("\"已核销\"")
                .contains("\"商城\"")
                .contains("\"乐园满减券\"")
                .contains("\"138****8000\"")
                .contains("\"凯蒂会员\"")
                .doesNotContain("\"USED\"")
                .doesNotContain("\"MALL\"");
    }

    private Map<String, Object> baseCouponPackagePayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("packageName", "夏日券包");
        payload.put("packageType", "normal");
        payload.put("packageStockMode", "finite");
        payload.put("totalStock", 12);
        payload.put("claimLimitPerMember", 2);
        payload.put("channels", List.of("miniProgram"));
        payload.put("effectiveAt", "2026-06-20 10:00");
        payload.put("expiredAt", "2026-06-30 10:00");
        payload.put("packageItems", List.of(Map.of(
                "couponTemplateId", "coupon_tpl_1",
                "quantity", 1,
                "validityType", "fixed",
                "effectStartAt", "2026-06-20 10:00",
                "effectEndAt", "2026-06-30 10:00",
                "effectType", "fixedHour",
                "effectDelayHours", 8
        )));
        return payload;
    }

    private Map<String, Object> baseCampaignPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("campaignName", "暑期拉新活动");
        payload.put("campaignType", "activity");
        payload.put("title", "暑期拉新活动");
        payload.put("entryPlacement", "couponCenter");
        payload.put("triggerType", "manual");
        payload.put("startAt", "2026-06-20 10:00");
        payload.put("effectiveAt", "2026-06-20 10:00");
        payload.put("expiredAt", "2026-06-30 10:00");
        return payload;
    }

    private Map<String, Object> baseCouponPackageBatchPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("batchName", "618券包批次");
        payload.put("stockLimitMode", "finite");
        payload.put("totalStock", 12);
        payload.put("sendNumber", 2);
        payload.put("budgetAmount", 5000);
        payload.put("validityType", "afterIssue");
        payload.put("validDaysAfterIssue", 30);
        payload.put("effectType", "fixedHour");
        payload.put("effectDelayHours", 8);
        payload.put("startAt", "2026-06-20 10:00");
        payload.put("endAt", "2026-06-30 10:00");
        payload.put("channels", List.of("miniProgram"));
        payload.put("settlementSubject", "会员运营");
        return payload;
    }

    private Map<String, Object> baseClaimActivityPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("activityName", "暑期领券活动");
        payload.put("activityType", "couponCenter");
        payload.put("batchId", "batch_1");
        payload.put("placement", "couponCenter");
        payload.put("displayTab", "recommend");
        payload.put("claimMethod", "manualClaim");
        payload.put("pagePath", "/pages/member/coupon-center/index");
        payload.put("eligibilityType", "all");
        payload.put("participateLimitType", "total");
        payload.put("participateLimitTimes", 1);
        payload.put("giftJoinType", "wholeActivity");
        payload.put("giftSendType", "all");
        payload.put("claimLimitPerMember", 1);
        payload.put("sortOrder", 1);
        payload.put("startAt", "2026-06-20 10:00");
        payload.put("endAt", "2026-06-30 10:00");
        payload.put("giftItems", List.of(Map.of(
                "giftType", "coupon",
                "giftObjectId", "batch_1",
                "giftTotalCount", 10,
                "sendNumber", 1
        )));
        return payload;
    }

    private Map<String, Object> baseIssueTaskPayload(Map<String, Object> overrides) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskName", "定向发券");
        payload.put("batchId", "batch_1");
        payload.put("issueMode", "targeted");
        payload.put("issueTargetType", "singleMember");
        payload.put("targetMobile", "13800138000");
        payload.put("relateChannel", "manualGift");
        payload.put("sendNumber", 2);
        payload.put("validityType", "afterIssue");
        payload.put("validDaysAfterIssue", 30);
        payload.put("effectType", "fixedHour");
        payload.put("effectDelayHours", 0);
        payload.put("duplicateStrategy", "skipIssued");
        payload.put("blacklistPolicy", "skip");
        payload.put("issueItems", List.of(Map.of(
                "itemType", "coupon",
                "couponTemplateId", "coupon_tpl_1",
                "couponBatchId", "batch_1",
                "sendNumber", 2
        )));
        payload.putAll(overrides);
        return payload;
    }

    @Test
    void parseIssueTaskImportFileShouldSupportHeaderlessNumericXlsxAndDeduplicate() throws Exception {
        byte[] bytes;
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Sheet1");
            Row r0 = sheet.createRow(0);
            r0.createCell(0).setCellValue(18867105330d);
            Row r1 = sheet.createRow(1);
            r1.createCell(0).setCellValue("15618789180");
            Row r2 = sheet.createRow(2);
            r2.createCell(0).setCellValue(15618789180d);
            workbook.write(out);
            bytes = out.toByteArray();
        }
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "HKP-年卡赠送人群.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                bytes
        );
        when(mapper.findMemberProfilesByPhones(List.of("18867105330", "15618789180"))).thenReturn(List.of(
                new MemberProfileRow("HKP-MBR-001", "会员A", "15618789180", "oHkpOpenId001")
        ));

        Map<String, Object> result = repository.parseIssueTaskImportFile(file);

        assertThat(result.get("fileName")).isEqualTo("HKP-年卡赠送人群.xlsx");
        assertThat(result.get("hasHeader")).isEqualTo(false);
        assertThat(result.get("totalRows")).isEqualTo(3);
        assertThat(result.get("validCount")).isEqualTo(2);
        assertThat(result.get("duplicateCount")).isEqualTo(1);
        assertThat(result.get("invalidCount")).isEqualTo(0);
        assertThat(result.get("matchedMemberCount")).isEqualTo(1);
        assertThat(result.get("unmatchedCount")).isEqualTo(1);
        assertThat(result.get("recipientPhones")).isEqualTo(List.of("18867105330", "15618789180"));
    }

    @Test
    void parseIssueTaskImportFileShouldSupportHeaderedCsvAndFilterInvalidRows() {
        String csv = "\uFEFF手机号,备注\n13800138001,年卡\ninvalid-phone,错行\n+86 13800138001,重复\n13900139002,年卡\n";
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "HKP-import.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8)
        );
        when(mapper.findMemberProfilesByPhones(List.of("13800138001", "13900139002"))).thenReturn(List.of());

        Map<String, Object> result = repository.parseIssueTaskImportFile(file);

        assertThat(result.get("hasHeader")).isEqualTo(true);
        assertThat(result.get("totalRows")).isEqualTo(4);
        assertThat(result.get("validCount")).isEqualTo(2);
        assertThat(result.get("duplicateCount")).isEqualTo(1);
        assertThat(result.get("invalidCount")).isEqualTo(1);
        assertThat(result.get("recipientPhones")).isEqualTo(List.of("13800138001", "13900139002"));
        assertThat((List<?>) result.get("invalidSamples")).hasSize(1);
    }

    @Test
    void createIssueTaskShouldAcceptImportFileWithRecipientPhones() throws Exception {
        installRecordStore(Map.of());
        when(mapper.upsertIssueTask(anyString(), anyString(), anyString(), anyString(), anyString(),
                anyInt(), anyInt(), anyInt(), anyInt(), anyString(), anyString(), anyString(),
                anyString(), any())).thenReturn(1);
        Map<String, Object> payload = baseIssueTaskPayload(Map.of(
                "issueMode", "import",
                "issueTargetType", "importFile",
                "importFileName", "HKP-年卡赠送人群.xlsx",
                "recipientPhones", List.of("18867105330", "15618789180", "15618789180")
        ));
        payload.remove("targetMobile");

        MarketingAdminRecords.MarketingRecord created = repository.create(RecordType.ISSUE_TASK, payload);

        assertThat(created.get("issueTargetType")).isEqualTo("importFile");
        assertThat(created.get("importFileName")).isEqualTo("HKP-年卡赠送人群.xlsx");
        assertThat(created.get("recipientPhones")).isEqualTo(List.of("18867105330", "15618789180"));
        assertThat(created.get("estimatedMembers")).isEqualTo(2);
    }

    @Test
    void createIssueTaskShouldRejectImportFileWithoutRecipientPhones() {
        Map<String, Object> payload = baseIssueTaskPayload(Map.of(
                "issueMode", "import",
                "issueTargetType", "importFile",
                "importFileName", "HKP-empty.xlsx"
        ));
        payload.remove("targetMobile");

        assertThatThrownBy(() -> repository.create(RecordType.ISSUE_TASK, payload))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).code())
                .isEqualTo("ADMIN_MARKETING_ISSUE_TASK_FIELD_REQUIRED");
    }

    private void installRecordStore(Map<String, Map<String, Object>> seed) throws Exception {
        Map<String, String> payloadStore = new LinkedHashMap<>();
        for (Map.Entry<String, Map<String, Object>> entry : seed.entrySet()) {
            payloadStore.put(entry.getKey(), objectMapper.writeValueAsString(entry.getValue()));
        }
        when(mapper.upsertRecord(anyString(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString(), any())).thenAnswer(invocation -> {
            payloadStore.put(
                    key(invocation.getArgument(0), invocation.getArgument(1)),
                    invocation.getArgument(5)
            );
            return 1;
        });
        when(mapper.findRecordByIdentity(anyString(), anyString())).thenAnswer(invocation -> {
            String tableName = invocation.getArgument(0);
            String identity = invocation.getArgument(1);
            String payload = payloadStore.get(key(tableName, identity));
            if (payload == null) {
                return null;
            }
            return row(tableName, identity, payload);
        });
        when(mapper.upsertPromotionExchangeCode(anyString(), anyString(), anyString(), any(), anyString(), any()))
                .thenReturn(1);
        when(mapper.findExchangeCodeSnapshots(any())).thenReturn(List.of());
    }

    private Map<String, Object> publishedCouponTemplate(String templateId) {
        return new LinkedHashMap<>(Map.of(
                "couponTemplateId", templateId,
                "title", "已发布券模板",
                "couponType", "amount",
                "publishStatus", "published"
        ));
    }

    private Map<String, Object> offlineCouponTemplate(String templateId) {
        return new LinkedHashMap<>(Map.of(
                "couponTemplateId", templateId,
                "title", "下架券模板",
                "couponType", "amount",
                "publishStatus", "offline"
        ));
    }

    private MarketingRow row(String tableName, String recordId, String payload) throws JacksonException {
        Map<String, Object> fields = objectMapper.readValue(payload, MAP_TYPE);
        OffsetDateTime now = OffsetDateTime.now();
        return new MarketingRow(
                "1",
                recordId,
                title(fields),
                String.valueOf(fields.getOrDefault("publishStatus", "draft")),
                status(tableName, fields),
                payload,
                String.valueOf(fields.getOrDefault("operator", "当前用户")),
                now,
                now
        );
    }

    private String title(Map<String, Object> fields) {
        for (String key : List.of("taskName", "packageName", "title")) {
            Object value = fields.get(key);
            if (value != null && !String.valueOf(value).isBlank()) {
                return String.valueOf(value);
            }
        }
        return "营销记录";
    }

    private String status(String tableName, Map<String, Object> fields) {
        if (tableName.contains("issue_task")) {
            return String.valueOf(fields.getOrDefault("taskStatus", "waiting"));
        }
        if (tableName.contains("coupon_package")) {
            return String.valueOf(fields.getOrDefault("packageStatus", "draft"));
        }
        return "";
    }

    private String key(String tableName, String recordId) {
        return tableName + "|" + recordId;
    }
}
