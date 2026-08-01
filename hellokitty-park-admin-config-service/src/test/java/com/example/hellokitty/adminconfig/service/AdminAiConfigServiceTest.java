package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.client.kimi.KimiChatClient;
import com.example.hellokitty.adminconfig.client.kimi.KimiPriceChangeParse;
import com.example.hellokitty.adminconfig.dto.ai.AiConfigRecords;
import com.example.hellokitty.adminconfig.dto.hotel.HotelInventoryDayView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelProfileView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelRoomView;
import com.example.hellokitty.adminconfig.dto.hotel.HotelSharedRecords;
import com.example.hellokitty.adminconfig.dto.mall.MallAdminRecords;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryBatchUpdateRequest;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryBatchUpdateResponse;
import com.example.hellokitty.adminconfig.dto.ticket.TicketInventoryDayView;
import com.example.hellokitty.adminconfig.dto.ticket.TicketProductView;
import com.example.hellokitty.adminconfig.repository.AdminAiConfigDraftRepository;
import com.example.hellokitty.adminconfig.repository.HotelAdminRepository;
import com.example.hellokitty.adminconfig.repository.MallAdminRepository;
import com.example.hellokitty.adminconfig.repository.TicketAdminRepository;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminAiConfigServiceTest {

    private final KimiChatClient kimiChatClient = mock(KimiChatClient.class);

    private final AdminAiConfigDraftRepository draftRepository = mock(AdminAiConfigDraftRepository.class);

    private final TicketAdminRepository ticketAdminRepository = mock(TicketAdminRepository.class);

    private final HotelAdminRepository hotelAdminRepository = mock(HotelAdminRepository.class);

    private final MallAdminRepository mallAdminRepository = mock(MallAdminRepository.class);

    private final TicketAdminService ticketAdminService = mock(TicketAdminService.class);

    private final HotelAdminService hotelAdminService = mock(HotelAdminService.class);

    private final MallAdminService mallAdminService = mock(MallAdminService.class);

    private final AdminAiConfigService service = new AdminAiConfigService(
            kimiChatClient,
            draftRepository,
            ticketAdminRepository,
            hotelAdminRepository,
            mallAdminRepository,
            ticketAdminService,
            hotelAdminService,
            mallAdminService
    );

    /**
     * 目录上下文构建会扫描三类 repository，默认给空目录；各用例再按需覆盖为真实数据。
     */
    @BeforeEach
    void stubEmptyCatalogQueries() {
        when(ticketAdminRepository.findProducts(isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(0, List.of()));
        when(hotelAdminRepository.findProfiles(isNull(), isNull(), eq(1), eq(100)))
                .thenReturn(new PageResult<>(0, List.of()));
        when(hotelAdminRepository.findRooms(isNull(), isNull(), isNull(), eq(1), eq(100)))
                .thenReturn(new PageResult<>(0, List.of()));
        when(hotelAdminRepository.findRooms(isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(0, List.of()));
        when(mallAdminRepository.findProducts(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)
        )).thenReturn(new PageResult<>(0, List.of()));
    }

    @Test
    void createDraftFailsWhenInstructionIsNotPriceChange() {
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull()))
                .thenReturn(new KimiPriceChangeParse(false, null, "仅支持门票、酒店和商城商品的价格变更", List.of()));

        assertThatThrownBy(() -> service.createDraft(new AiConfigRecords.CreateDraftRequest("把今天天气调成晴天", null, null), user()))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AI_PARSE_FAILED");
        verify(draftRepository, never()).createDraft(anyString(), anyString(), anyString(), any(), anyString());
    }

    @Test
    void createDraftResolvesTicketSkuAndConvertsYuanToCent() {
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull()))
                .thenReturn(new KimiPriceChangeParse(true, "十一期间成人票调整为128元", null, List.of(
                        operation("TICKET", "成人票", null, null, null, null, null,
                                "2026-10-01", "2026-10-07", null, "128")
                )));
        when(ticketAdminRepository.findProducts(isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(1, List.of(ticketProduct())));
        when(ticketAdminRepository.findInventoryDays(
                eq("HKP-T-001"), eq("sku_hkp_adult"), eq("2026-10-01"), eq("2026-10-07"),
                isNull(), isNull(), eq(1), eq(1)
        )).thenReturn(new PageResult<>(1, List.of(ticketInventoryDay(9900L))));
        stubCreateDraftEcho();

        service.createDraft(new AiConfigRecords.CreateDraftRequest("十一期间成人票涨到128", null, null), user());

        ArgumentCaptor<List<AiConfigRecords.DraftItemView>> captor = ArgumentCaptor.forClass(List.class);
        verify(draftRepository).createDraft(
                anyString(),
                eq("十一期间成人票涨到128"),
                eq("十一期间成人票调整为128元"),
                captor.capture(),
                eq("ACC_HKP_AI_UAT/hkp_ai_admin")
        );
        assertThat(captor.getValue()).hasSize(1);
        AiConfigRecords.DraftItemView item = captor.getValue().get(0);
        assertThat(item.domain()).isEqualTo("TICKET");
        assertThat(item.priceCent()).isEqualTo(12800L);
        assertThat(item.currentPriceCent()).isEqualTo(9900L);
        assertThat(item.targetLabel()).contains("成人票").contains("2026-10-01~2026-10-07");
        assertThat(item.detail())
                .containsEntry("productCode", "HKP-T-001")
                .containsEntry("skuId", "sku_hkp_adult")
                .containsEntry("startDate", "2026-10-01")
                .containsEntry("endDate", "2026-10-07");
    }

    @Test
    void createDraftReturnsAmbiguousWhenTicketTargetMatchesMultipleSkus() {
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull()))
                .thenReturn(new KimiPriceChangeParse(true, "成人票调整为128元", null, List.of(
                        operation("TICKET", "成人票", null, null, null, null, null,
                                "2026-10-01", "2026-10-07", null, "128")
                )));
        when(ticketAdminRepository.findProducts(isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(2, List.of(
                        ticketProduct(),
                        ticketProduct("HKP-T-002", "HelloKitty乐园夜场票")
                )));
        when(ticketAdminRepository.findInventoryDays(
                anyString(), anyString(), anyString(), anyString(), isNull(), isNull(), eq(1), eq(1)
        )).thenReturn(new PageResult<>(1, List.of(ticketInventoryDay(9900L))));

        AiConfigRecords.CreateDraftResult result = service.createDraft(
                new AiConfigRecords.CreateDraftRequest("成人票涨到128", null, null), user());

        assertThat(result).isInstanceOf(AiConfigRecords.AmbiguousDraftResult.class);
        AiConfigRecords.AmbiguousDraftResult ambiguous = (AiConfigRecords.AmbiguousDraftResult) result;
        assertThat(ambiguous.status()).isEqualTo("AMBIGUOUS");
        assertThat(ambiguous.instruction()).isEqualTo("成人票涨到128");
        assertThat(ambiguous.summary()).isEqualTo("成人票调整为128元");
        assertThat(ambiguous.ambiguity().message()).isEqualTo("找到多个匹配的票种，请选择要调整的对象");
        assertThat(ambiguous.ambiguity().operation().targetName()).isEqualTo("成人票");
        assertThat(ambiguous.ambiguity().operation().priceYuan()).isEqualByComparingTo(new BigDecimal("128"));
        assertThat(ambiguous.ambiguity().candidates()).hasSize(2);
        assertThat(ambiguous.ambiguity().candidates())
                .extracting(AiConfigRecords.AmbiguousCandidateView::key)
                .containsExactly("HKP-T-001|sku_hkp_adult", "HKP-T-002|sku_hkp_adult");
        assertThat(ambiguous.ambiguity().candidates())
                .extracting(AiConfigRecords.AmbiguousCandidateView::label)
                .containsExactly("HelloKitty乐园单日票(编码HKP-T-001)/成人票", "HelloKitty乐园夜场票(编码HKP-T-002)/成人票");
        assertThat(ambiguous.ambiguity().candidates())
                .allSatisfy(candidate -> assertThat(candidate.currentPriceCent()).isEqualTo(9900L));
        assertThat(ambiguous.ambiguity().candidates().get(0).detail())
                .containsEntry("productCode", "HKP-T-001")
                .containsEntry("skuId", "sku_hkp_adult");
        verify(draftRepository, never()).createDraft(anyString(), anyString(), anyString(), any(), anyString());
    }

    @Test
    void createDraftResolvesTicketByProductWhenSkuNameHoldsProductTitle() {
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull()))
                .thenReturn(new KimiPriceChangeParse(true, "夜公园票今天调整为181元", null, List.of(
                        operation("TICKET", "夜公园票", null, "夜公园票", null, null, null,
                                "2026-10-01", "2026-10-01", null, "181")
                )));
        when(ticketAdminRepository.findProducts(isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(1, List.of(nightParkTicketProduct("10734"))));
        when(ticketAdminRepository.findInventoryDays(
                eq("10734"), eq("sku_hkp_standard"), eq("2026-10-01"), eq("2026-10-01"),
                isNull(), isNull(), eq(1), eq(1)
        )).thenReturn(new PageResult<>(1, List.of(ticketInventoryDay(15100L))));
        stubCreateDraftEcho();

        service.createDraft(new AiConfigRecords.CreateDraftRequest("夜公园票 今天的价格改成 181", null, null), user());

        ArgumentCaptor<List<AiConfigRecords.DraftItemView>> captor = ArgumentCaptor.forClass(List.class);
        verify(draftRepository).createDraft(anyString(), anyString(), anyString(), captor.capture(), anyString());
        assertThat(captor.getValue()).hasSize(1);
        AiConfigRecords.DraftItemView item = captor.getValue().get(0);
        assertThat(item.domain()).isEqualTo("TICKET");
        assertThat(item.priceCent()).isEqualTo(18100L);
        assertThat(item.currentPriceCent()).isEqualTo(15100L);
        assertThat(item.detail())
                .containsEntry("productCode", "10734")
                .containsEntry("skuId", "sku_hkp_standard")
                .containsEntry("skuName", "标准票");
    }

    @Test
    void createDraftReturnsAmbiguousWithProductCodesWhenSameTitleTicketProducts() {
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull()))
                .thenReturn(new KimiPriceChangeParse(true, "夜公园票今天调整为181元", null, List.of(
                        operation("TICKET", "夜公园票", null, "夜公园票", null, null, null,
                                "2026-10-01", "2026-10-01", null, "181")
                )));
        when(ticketAdminRepository.findProducts(isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(2, List.of(
                        nightParkTicketProduct("10734"),
                        nightParkTicketProduct("10822")
                )));
        when(ticketAdminRepository.findInventoryDays(
                anyString(), anyString(), anyString(), anyString(), isNull(), isNull(), eq(1), eq(1)
        )).thenReturn(new PageResult<>(1, List.of(ticketInventoryDay(18000L))));

        AiConfigRecords.CreateDraftResult result = service.createDraft(
                new AiConfigRecords.CreateDraftRequest("夜公园票 今天的价格改成 181", null, null), user());

        assertThat(result).isInstanceOf(AiConfigRecords.AmbiguousDraftResult.class);
        AiConfigRecords.AmbiguousDraftResult ambiguous = (AiConfigRecords.AmbiguousDraftResult) result;
        assertThat(ambiguous.status()).isEqualTo("AMBIGUOUS");
        assertThat(ambiguous.ambiguity().candidates()).hasSize(2);
        assertThat(ambiguous.ambiguity().candidates())
                .extracting(AiConfigRecords.AmbiguousCandidateView::key)
                .containsExactly("10734|sku_hkp_standard", "10822|sku_hkp_standard");
        assertThat(ambiguous.ambiguity().candidates())
                .extracting(AiConfigRecords.AmbiguousCandidateView::label)
                .containsExactly("夜公园票(编码10734)/标准票", "夜公园票(编码10822)/标准票");
        assertThat(ambiguous.ambiguity().candidates())
                .allSatisfy(candidate -> assertThat(candidate.currentPriceCent()).isEqualTo(18000L));
    }

    @Test
    void resolveDraftCreatesDraftWhenCandidateKeyValid() {
        when(ticketAdminRepository.findProducts(isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(2, List.of(
                        nightParkTicketProduct("10734"),
                        nightParkTicketProduct("10822")
                )));
        when(ticketAdminRepository.findInventoryDays(
                anyString(), anyString(), anyString(), anyString(), isNull(), isNull(), eq(1), eq(1)
        )).thenReturn(new PageResult<>(1, List.of(ticketInventoryDay(18000L))));
        stubCreateDraftEcho();
        KimiPriceChangeParse.KimiPriceChangeOperation operation = operation(
                "TICKET", "夜公园票", null, "夜公园票", null, null, null,
                "2026-10-01", "2026-10-01", null, "181");

        AiConfigRecords.DraftView draft = service.resolveDraft(new AiConfigRecords.ResolveDraftRequest(
                "夜公园票 今天的价格改成 181", operation, "10822|sku_hkp_standard"), user());

        verify(kimiChatClient, never()).extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull());
        ArgumentCaptor<List<AiConfigRecords.DraftItemView>> captor = ArgumentCaptor.forClass(List.class);
        verify(draftRepository).createDraft(
                anyString(), eq("夜公园票 今天的价格改成 181"), anyString(), captor.capture(),
                eq("ACC_HKP_AI_UAT/hkp_ai_admin"));
        assertThat(captor.getValue()).hasSize(1);
        AiConfigRecords.DraftItemView item = captor.getValue().get(0);
        assertThat(item.domain()).isEqualTo("TICKET");
        assertThat(item.priceCent()).isEqualTo(18100L);
        assertThat(item.currentPriceCent()).isEqualTo(18000L);
        assertThat(item.targetLabel()).contains("夜公园票").contains("2026-10-01");
        assertThat(item.detail())
                .containsEntry("productCode", "10822")
                .containsEntry("skuId", "sku_hkp_standard");
        assertThat(draft.status()).isEqualTo("DRAFT");
    }

    @Test
    void resolveDraftFailsWhenCandidateKeyInvalid() {
        when(ticketAdminRepository.findProducts(isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(2, List.of(
                        nightParkTicketProduct("10734"),
                        nightParkTicketProduct("10822")
                )));
        when(ticketAdminRepository.findInventoryDays(
                anyString(), anyString(), anyString(), anyString(), isNull(), isNull(), eq(1), eq(1)
        )).thenReturn(new PageResult<>(1, List.of(ticketInventoryDay(18000L))));
        KimiPriceChangeParse.KimiPriceChangeOperation operation = operation(
                "TICKET", "夜公园票", null, "夜公园票", null, null, null,
                "2026-10-01", "2026-10-01", null, "181");

        assertThatThrownBy(() -> service.resolveDraft(new AiConfigRecords.ResolveDraftRequest(
                "夜公园票 今天的价格改成 181", operation, "99999|sku_hkp_standard"), user()))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AI_CANDIDATE_INVALID");
        verify(draftRepository, never()).createDraft(anyString(), anyString(), anyString(), any(), anyString());
    }

    @Test
    void createDraftAnswersQueryWhenIntentIsQuery() {
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull()))
                .thenReturn(new KimiPriceChangeParse(true, null, null, "QUERY", "夜公园票", null, List.of()));
        when(ticketAdminRepository.findProducts(isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(2, List.of(
                        nightParkTicketProduct("10734"),
                        nightParkTicketProduct("10822")
                )));
        when(ticketAdminRepository.findInventoryDays(
                anyString(), anyString(), anyString(), anyString(), isNull(), isNull(), eq(1), eq(1)
        )).thenReturn(new PageResult<>(1, List.of(ticketInventoryDay(18000L))));

        AiConfigRecords.CreateDraftResult result = service.createDraft(
                new AiConfigRecords.CreateDraftRequest("夜公园票有几个", null, null), user());

        assertThat(result).isInstanceOf(AiConfigRecords.AnswerResult.class);
        AiConfigRecords.AnswerResult answer = (AiConfigRecords.AnswerResult) result;
        assertThat(answer.status()).isEqualTo("ANSWER");
        assertThat(answer.instruction()).isEqualTo("夜公园票有几个");
        assertThat(answer.answer())
                .contains("目录中有 2 个夜公园票")
                .contains("编码 10734（票种：标准票，今天售价 180 元）")
                .contains("编码 10822（票种：标准票，今天售价 180 元）");
        verify(draftRepository, never()).createDraft(anyString(), anyString(), anyString(), any(), anyString());
    }

    @Test
    void createDraftReturnsAmbiguousWhenMallProductHasMultipleSkus() {
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull()))
                .thenReturn(new KimiPriceChangeParse(true, "保温杯售价改成39.9", null, List.of(
                        operation("MALL", "保温杯", null, null, null, null, null,
                                null, null, null, "39.9")
                )));
        when(mallAdminRepository.findProducts(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)
        )).thenReturn(new PageResult<>(1, List.of(mallProduct())));

        AiConfigRecords.CreateDraftResult result = service.createDraft(
                new AiConfigRecords.CreateDraftRequest("把保温杯售价改成39.9", null, null), user());

        assertThat(result).isInstanceOf(AiConfigRecords.AmbiguousDraftResult.class);
        AiConfigRecords.AmbiguousDraftResult ambiguous = (AiConfigRecords.AmbiguousDraftResult) result;
        assertThat(ambiguous.status()).isEqualTo("AMBIGUOUS");
        assertThat(ambiguous.ambiguity().message()).isEqualTo("找到多个匹配的商城规格，请选择要调整的对象");
        assertThat(ambiguous.ambiguity().candidates()).hasSize(2);
        assertThat(ambiguous.ambiguity().candidates())
                .extracting(AiConfigRecords.AmbiguousCandidateView::key)
                .containsExactly("SPU-HKP-CUP|SKU-HKP-CUP-01", "SPU-HKP-CUP|SKU-HKP-CUP-02");
        assertThat(ambiguous.ambiguity().candidates())
                .extracting(AiConfigRecords.AmbiguousCandidateView::label)
                .containsExactly("HelloKitty保温杯/红色(SKU:SKU-HKP-CUP-01)", "HelloKitty保温杯/粉色(SKU:SKU-HKP-CUP-02)");
        assertThat(ambiguous.ambiguity().candidates())
                .extracting(AiConfigRecords.AmbiguousCandidateView::currentPriceCent)
                .containsExactly(2990L, 3490L);
        verify(draftRepository, never()).createDraft(anyString(), anyString(), anyString(), any(), anyString());
    }

    @Test
    void createDraftFailsWhenBothInstructionAndImageBlank() {
        assertThatThrownBy(() -> service.createDraft(
                new AiConfigRecords.CreateDraftRequest(" ", null, null), user()))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("调价需求不能为空")
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AI_PARSE_FAILED");
        verify(kimiChatClient, never()).extractPriceChanges(anyString(), any(), anyString(), any(), any());
    }

    @Test
    void createDraftRejectsOversizeImage() {
        String oversizeImage = Base64.getEncoder().encodeToString(new byte[5 * 1024 * 1024 + 1]);

        assertThatThrownBy(() -> service.createDraft(
                new AiConfigRecords.CreateDraftRequest(null, oversizeImage, "image/png"), user()))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("5MB")
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AI_IMAGE_TOO_LARGE");
        verify(kimiChatClient, never()).extractPriceChanges(anyString(), any(), anyString(), any(), any());
    }

    @Test
    void createDraftAllowsImageWithoutInstruction() {
        String imageBase64 = Base64.getEncoder().encodeToString("HKP-AI-IMAGE".getBytes());
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), anyString(), anyString()))
                .thenReturn(new KimiPriceChangeParse(true, "把夜公园票今天的价格改成181元", null, List.of(
                        operation("TICKET", "夜公园票", null, null, null, null, null,
                                "2026-10-01", "2026-10-01", null, "181")
                )));
        when(ticketAdminRepository.findProducts(isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(1, List.of(nightParkTicketProduct("10734"))));
        when(ticketAdminRepository.findInventoryDays(
                eq("10734"), eq("sku_hkp_standard"), eq("2026-10-01"), eq("2026-10-01"),
                isNull(), isNull(), eq(1), eq(1)
        )).thenReturn(new PageResult<>(1, List.of(ticketInventoryDay(18000L))));
        stubCreateDraftEcho();

        service.createDraft(new AiConfigRecords.CreateDraftRequest(null, imageBase64, "image/png"), user());

        verify(kimiChatClient).extractPriceChanges(
                eq("识别图片中的调价需求并解析"), any(), anyString(), eq(imageBase64), eq("image/png"));
    }

    @Test
    void createDraftMatchesExactProductCodeWithoutAmbiguity() {
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull()))
                .thenReturn(new KimiPriceChangeParse(true, "10822今天调整为181元", null, List.of(
                        operation("TICKET", "10822", null, null, null, null, null,
                                "2026-10-01", "2026-10-01", null, "181")
                )));
        when(ticketAdminRepository.findProducts(isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(2, List.of(
                        nightParkTicketProduct("10734"),
                        nightParkTicketProduct("10822")
                )));
        when(ticketAdminRepository.findInventoryDays(
                anyString(), anyString(), anyString(), anyString(), isNull(), isNull(), eq(1), eq(1)
        )).thenReturn(new PageResult<>(1, List.of(ticketInventoryDay(18000L))));
        stubCreateDraftEcho();

        AiConfigRecords.CreateDraftResult result = service.createDraft(
                new AiConfigRecords.CreateDraftRequest("10822 今天的价格改成181", null, null), user());

        assertThat(result).isInstanceOf(AiConfigRecords.DraftView.class);
        ArgumentCaptor<List<AiConfigRecords.DraftItemView>> captor = ArgumentCaptor.forClass(List.class);
        verify(draftRepository).createDraft(anyString(), anyString(), anyString(), captor.capture(), anyString());
        assertThat(captor.getValue()).hasSize(1);
        assertThat(captor.getValue().get(0).detail())
                .containsEntry("productCode", "10822")
                .containsEntry("skuId", "sku_hkp_standard");
    }

    @Test
    void createDraftFuzzyMatchesDecoratedTicketTitle() {
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull()))
                .thenReturn(new KimiPriceChangeParse(true, "暑期夜公园畅玩票今天调整为181元", null, List.of(
                        operation("TICKET", "暑期夜公园畅玩票", null, null, null, null, null,
                                "2026-10-01", "2026-10-01", null, "181")
                )));
        when(ticketAdminRepository.findProducts(isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(1, List.of(ticketProduct(
                        "HKP-T-009",
                        "【夏日特辑】暑期夜公园畅玩（限购3张）",
                        List.of(skuRule("HKP-T-009", "sku_hkp_standard", "标准票", 15100L))
                ))));
        when(ticketAdminRepository.findInventoryDays(
                eq("HKP-T-009"), eq("sku_hkp_standard"), eq("2026-10-01"), eq("2026-10-01"),
                isNull(), isNull(), eq(1), eq(1)
        )).thenReturn(new PageResult<>(1, List.of(ticketInventoryDay(15100L))));
        stubCreateDraftEcho();

        service.createDraft(new AiConfigRecords.CreateDraftRequest("暑期夜公园畅玩票 今天改成 181", null, null), user());

        ArgumentCaptor<List<AiConfigRecords.DraftItemView>> captor = ArgumentCaptor.forClass(List.class);
        verify(draftRepository).createDraft(anyString(), anyString(), anyString(), captor.capture(), anyString());
        assertThat(captor.getValue()).hasSize(1);
        AiConfigRecords.DraftItemView item = captor.getValue().get(0);
        assertThat(item.domain()).isEqualTo("TICKET");
        assertThat(item.priceCent()).isEqualTo(18100L);
        assertThat(item.currentPriceCent()).isEqualTo(15100L);
        assertThat(item.detail())
                .containsEntry("productCode", "HKP-T-009")
                .containsEntry("productTitle", "【夏日特辑】暑期夜公园畅玩（限购3张）")
                .containsEntry("skuId", "sku_hkp_standard");
    }

    @Test
    void createDraftSuggestsNearMissWhenTicketNotFound() {
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull()))
                .thenReturn(new KimiPriceChangeParse(true, "暑期夜公园畅玩票今天调整为181元", null, List.of(
                        operation("TICKET", "暑期夜公园畅玩票", null, null, null, null, null,
                                "2026-10-01", "2026-10-01", null, "181")
                )));
        when(ticketAdminRepository.findProducts(isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(1, List.of(ticketProduct(
                        "HKP-T-010",
                        "夜公园门票",
                        List.of(skuRule("HKP-T-010", "sku_hkp_standard", "标准票", 9900L))
                ))));

        assertThatThrownBy(() -> service.createDraft(
                new AiConfigRecords.CreateDraftRequest("暑期夜公园畅玩票 今天改成 181", null, null), user()))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("你是不是指：夜公园门票(编码HKP-T-010)")
                .hasMessageContaining("请到对应控制台核对准确名称后重试")
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AI_PARSE_FAILED");
    }

    @Test
    void createDraftPassesCatalogTextToKimiClient() {
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull()))
                .thenReturn(new KimiPriceChangeParse(true, "把夜公园票今天的价格改成22元", null, List.of(
                        operation("TICKET", "夜公园票", null, null, null, null, null,
                                "2026-10-01", "2026-10-01", null, "22")
                )));
        when(ticketAdminRepository.findProducts(isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(1, List.of(nightParkTicketProduct("10734"))));
        when(hotelAdminRepository.findProfiles(isNull(), isNull(), eq(1), eq(100)))
                .thenReturn(new PageResult<>(1, List.of(hotelProfile())));
        when(hotelAdminRepository.findRooms(isNull(), isNull(), isNull(), eq(1), eq(100)))
                .thenReturn(new PageResult<>(1, List.of(hotelRoom())));
        when(mallAdminRepository.findProducts(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)
        )).thenReturn(new PageResult<>(1, List.of(mallProduct())));
        when(ticketAdminRepository.findInventoryDays(
                eq("10734"), eq("sku_hkp_standard"), eq("2026-10-01"), eq("2026-10-01"),
                isNull(), isNull(), eq(1), eq(1)
        )).thenReturn(new PageResult<>(1, List.of(ticketInventoryDay(15100L))));
        stubCreateDraftEcho();

        service.createDraft(new AiConfigRecords.CreateDraftRequest(
                "夜公园票 票有几个 帮我查询下 我要改价 22 今天的价格改掉", null, null), user());

        ArgumentCaptor<String> catalogCaptor = ArgumentCaptor.forClass(String.class);
        verify(kimiChatClient).extractPriceChanges(
                eq("夜公园票 票有几个 帮我查询下 我要改价 22 今天的价格改掉"), any(), catalogCaptor.capture(),
                isNull(), isNull());
        assertThat(catalogCaptor.getValue())
                .contains("门票目录：")
                .contains("夜公园票(编码10734，票种：标准票)")
                .contains("酒店目录：")
                .contains("银润锦江城堡酒店：大床房(计划：标准价)")
                .contains("商城目录：")
                .contains("HelloKitty保温杯(编码HKP-MALL-CUP，规格：红色、粉色)");
    }

    @Test
    void createDraftResolvesHotelRoomAndRoundsPrice() {
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull()))
                .thenReturn(new KimiPriceChangeParse(true, "10月1日到7日大床房房价调到688", null, List.of(
                        operation("HOTEL", "大床房", null, null, null, "大床房", null,
                                "2026-10-01", "2026-10-07", null, "688")
                )));
        when(hotelAdminRepository.findProfiles(isNull(), isNull(), eq(1), eq(100)))
                .thenReturn(new PageResult<>(1, List.of(hotelProfile())));
        when(hotelAdminRepository.findRooms(isNull(), isNull(), isNull(), eq(1), eq(200)))
                .thenReturn(new PageResult<>(1, List.of(hotelRoom())));
        when(hotelAdminRepository.findInventoryDays(
                eq("HTL-HKP-001"), eq("RT-HKP-KING"), eq("RP-HKP-STD"),
                eq("2026-10-01"), eq("2026-10-07"), isNull(), eq(1), eq(1)
        )).thenReturn(new PageResult<>(1, List.of(hotelInventoryDay(59900L))));
        stubCreateDraftEcho();

        service.createDraft(new AiConfigRecords.CreateDraftRequest("10月1日到7日大床房房价调到688", null, null), user());

        ArgumentCaptor<List<AiConfigRecords.DraftItemView>> captor = ArgumentCaptor.forClass(List.class);
        verify(draftRepository).createDraft(anyString(), anyString(), anyString(), captor.capture(), anyString());
        assertThat(captor.getValue()).hasSize(1);
        AiConfigRecords.DraftItemView item = captor.getValue().get(0);
        assertThat(item.domain()).isEqualTo("HOTEL");
        assertThat(item.priceCent()).isEqualTo(68800L);
        assertThat(item.currentPriceCent()).isEqualTo(59900L);
        assertThat(item.targetLabel()).contains("银润锦江城堡酒店").contains("大床房").contains("标准价");
        assertThat(item.detail())
                .containsEntry("hotelId", "HTL-HKP-001")
                .containsEntry("roomTypeId", "RT-HKP-KING")
                .containsEntry("ratePlanId", "RP-HKP-STD");
    }

    @Test
    void createDraftRoundsMallPriceHalfUp() {
        when(kimiChatClient.extractPriceChanges(anyString(), any(), anyString(), isNull(), isNull()))
                .thenReturn(new KimiPriceChangeParse(true, "保温杯售价改成39.995", null, List.of(
                        operation("MALL", "保温杯", null, null, null, null, null,
                                null, null, null, "39.995")
                )));
        when(mallAdminRepository.findProducts(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull(), isNull(), eq(1), eq(200)
        )).thenReturn(new PageResult<>(1, List.of(mallProduct(List.of(mallSku("SKU-HKP-CUP-01", "红色", 2990L))))));
        stubCreateDraftEcho();

        service.createDraft(new AiConfigRecords.CreateDraftRequest("把保温杯售价改成39.995", null, null), user());

        ArgumentCaptor<List<AiConfigRecords.DraftItemView>> captor = ArgumentCaptor.forClass(List.class);
        verify(draftRepository).createDraft(anyString(), anyString(), anyString(), captor.capture(), anyString());
        assertThat(captor.getValue()).hasSize(1);
        AiConfigRecords.DraftItemView item = captor.getValue().get(0);
        assertThat(item.domain()).isEqualTo("MALL");
        assertThat(item.priceCent()).isEqualTo(4000L);
        assertThat(item.currentPriceCent()).isEqualTo(2990L);
        assertThat(item.detail())
                .containsEntry("productId", "SPU-HKP-CUP")
                .containsEntry("skuId", "SKU-HKP-CUP-01");
    }

    @Test
    void applyDraftFailsWhenAlreadyApplied() {
        when(draftRepository.findRequired("draft-hkp-1")).thenReturn(draftView("draft-hkp-1", "APPLIED", List.of()));

        assertThatThrownBy(() -> service.applyDraft("draft-hkp-1", user()))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_AI_DRAFT_ALREADY_APPLIED");
        verify(ticketAdminService, never()).updateInventoryBatch(any());
    }

    @Test
    void applyDraftExpandsTicketRangeToPerDayItems() {
        Map<String, Object> detail = Map.of(
                "productCode", "HKP-T-001",
                "skuId", "sku_hkp_adult",
                "startDate", "2026-10-01",
                "endDate", "2026-10-03"
        );
        when(draftRepository.findRequired("draft-hkp-2")).thenReturn(draftView("draft-hkp-2", "DRAFT", List.of(
                new AiConfigRecords.DraftItemView("TICKET", "成人票 2026-10-01~2026-10-03", 9900L, 12800L, detail)
        )));
        when(ticketAdminService.updateInventoryBatch(any()))
                .thenReturn(new TicketInventoryBatchUpdateResponse(3, 0, List.of()));

        AiConfigRecords.ApplyDraftResponse response = service.applyDraft("draft-hkp-2", user());

        ArgumentCaptor<TicketInventoryBatchUpdateRequest> captor =
                ArgumentCaptor.forClass(TicketInventoryBatchUpdateRequest.class);
        verify(ticketAdminService).updateInventoryBatch(captor.capture());
        List<TicketInventoryBatchUpdateRequest.Item> items = captor.getValue().safeItems();
        assertThat(items).hasSize(3);
        assertThat(items).extracting(TicketInventoryBatchUpdateRequest.Item::date)
                .containsExactly("2026-10-01", "2026-10-02", "2026-10-03");
        assertThat(items).allSatisfy(item -> {
            assertThat(item.productCode()).isEqualTo("HKP-T-001");
            assertThat(item.skuId()).isEqualTo("sku_hkp_adult");
            assertThat(item.price()).isEqualTo(12800L);
        });
        assertThat(captor.getValue().operator()).isEqualTo("ACC_HKP_AI_UAT/hkp_ai_admin");
        assertThat(response.status()).isEqualTo("APPLIED");
        assertThat(response.appliedItems()).isEqualTo(1);
        verify(draftRepository).updateApplyResult(eq("draft-hkp-2"), eq("APPLIED"),
                eq("ACC_HKP_AI_UAT/hkp_ai_admin"), anyString());
    }

    @Test
    void applyDraftMarksFailedWhenItemThrows() {
        Map<String, Object> detail = Map.of(
                "productId", "SPU-HKP-CUP",
                "skuId", "SKU-HKP-CUP-01"
        );
        when(draftRepository.findRequired("draft-hkp-3")).thenReturn(draftView("draft-hkp-3", "DRAFT", List.of(
                new AiConfigRecords.DraftItemView("MALL", "保温杯/标准规格", 2990L, 3990L, detail)
        )));
        when(mallAdminService.product("SPU-HKP-CUP")).thenReturn(mallProduct());
        when(mallAdminService.updateProduct(anyString(), any()))
                .thenThrow(new BizException("ADMIN_MALL_PRODUCT_INVALID", "商城商品保存失败"));

        AiConfigRecords.ApplyDraftResponse response = service.applyDraft("draft-hkp-3", user());

        assertThat(response.status()).isEqualTo("FAILED");
        assertThat(response.appliedItems()).isZero();
        assertThat(response.message()).contains("保温杯/标准规格").contains("商城商品保存失败");
        verify(draftRepository).updateApplyResult(eq("draft-hkp-3"), eq("FAILED"),
                eq("ACC_HKP_AI_UAT/hkp_ai_admin"), anyString());
    }

    @Test
    void applyDraftMallUpdatesOnlyTargetSkuPrice() {
        Map<String, Object> detail = Map.of(
                "productId", "SPU-HKP-CUP",
                "skuId", "SKU-HKP-CUP-01"
        );
        when(draftRepository.findRequired("draft-hkp-4")).thenReturn(draftView("draft-hkp-4", "DRAFT", List.of(
                new AiConfigRecords.DraftItemView("MALL", "保温杯/红色", 2990L, 3990L, detail)
        )));
        when(mallAdminService.product("SPU-HKP-CUP")).thenReturn(mallProduct());
        when(mallAdminService.updateProduct(anyString(), any())).thenReturn(mallProduct());

        AiConfigRecords.ApplyDraftResponse response = service.applyDraft("draft-hkp-4", user());

        ArgumentCaptor<MallAdminRecords.ProductUpsertRequest> captor =
                ArgumentCaptor.forClass(MallAdminRecords.ProductUpsertRequest.class);
        verify(mallAdminService).updateProduct(eq("SPU-HKP-CUP"), captor.capture());
        MallAdminRecords.ProductUpsertRequest request = captor.getValue();
        assertThat(request.skus()).hasSize(2);
        MallAdminRecords.Sku targetSku = request.skus().stream()
                .filter(sku -> sku.skuId().equals("SKU-HKP-CUP-01"))
                .findFirst()
                .orElseThrow();
        MallAdminRecords.Sku otherSku = request.skus().stream()
                .filter(sku -> sku.skuId().equals("SKU-HKP-CUP-02"))
                .findFirst()
                .orElseThrow();
        assertThat(targetSku.price()).isEqualTo(3990L);
        assertThat(otherSku.price()).isEqualTo(3490L);
        assertThat(request.minPrice()).isEqualTo(3490L);
        assertThat(request.maxPrice()).isEqualTo(3990L);
        assertThat(request.operator()).isEqualTo("ACC_HKP_AI_UAT/hkp_ai_admin");
        assertThat(response.status()).isEqualTo("APPLIED");
    }

    private void stubCreateDraftEcho() {
        when(draftRepository.createDraft(anyString(), anyString(), anyString(), any(), anyString()))
                .thenAnswer(invocation -> new AiConfigRecords.DraftView(
                        invocation.getArgument(0),
                        invocation.getArgument(1),
                        invocation.getArgument(2),
                        "DRAFT",
                        invocation.getArgument(3),
                        invocation.getArgument(4),
                        "2026-07-31 10:00",
                        null,
                        null,
                        null
                ));
    }

    private AiConfigRecords.DraftView draftView(String draftId, String status, List<AiConfigRecords.DraftItemView> items) {
        return new AiConfigRecords.DraftView(
                draftId,
                "十一期间成人票涨到128",
                "十一期间成人票调整为128元",
                status,
                items,
                "ACC_HKP_AI_UAT/hkp_ai_admin",
                "2026-07-31 10:00",
                null,
                null,
                null
        );
    }

    private KimiPriceChangeParse.KimiPriceChangeOperation operation(
            String domain,
            String targetName,
            String productName,
            String skuName,
            String hotelName,
            String roomTypeName,
            String ratePlanName,
            String startDate,
            String endDate,
            List<Integer> weekdays,
            String priceYuan
    ) {
        return new KimiPriceChangeParse.KimiPriceChangeOperation(
                domain,
                targetName,
                productName,
                skuName,
                hotelName,
                roomTypeName,
                ratePlanName,
                startDate,
                endDate,
                weekdays,
                priceYuan == null ? null : new BigDecimal(priceYuan)
        );
    }

    private AdminConsoleUser user() {
        return new AdminConsoleUser(
                "ACC_HKP_AI_UAT",
                "hkp_ai_admin",
                "海风",
                "hkp-token-1",
                Instant.parse("2026-07-31T12:00:00Z"),
                true
        );
    }

    private TicketProductView ticketProduct() {
        return ticketProduct("HKP-T-001", "HelloKitty乐园单日票");
    }

    private TicketProductView ticketProduct(String productCode, String title) {
        return ticketProduct(productCode, title, List.of(
                skuRule(productCode, "sku_hkp_adult", "成人票", 9900L),
                skuRule(productCode, "sku_hkp_child", "儿童票", 6900L)
        ));
    }

    private TicketProductView nightParkTicketProduct(String productCode) {
        return ticketProduct(productCode, "夜公园票", List.of(
                skuRule(productCode, "sku_hkp_standard", "标准票", 15100L)
        ));
    }

    private TicketProductView ticketProduct(String productCode, String title, List<TicketProductView.SkuRule> skuRules) {
        return new TicketProductView(
                "1",
                productCode,
                1,
                title,
                null,
                "singleDay",
                "ticket",
                null,
                "dateOnly",
                "limited",
                null,
                true,
                List.of(),
                "singleTraveler",
                List.of(),
                List.of(),
                null,
                null,
                List.of(),
                List.of(),
                null,
                9900L,
                9900L,
                "daily",
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                null,
                null,
                null,
                null,
                null,
                true,
                null,
                List.of(),
                List.of(),
                List.of(),
                true,
                false,
                true,
                List.of(),
                List.of(),
                skuRules,
                "published",
                List.of("miniProgram"),
                null,
                null,
                "system",
                null
        );
    }

    private TicketProductView.SkuRule skuRule(String productCode, String skuId, String name, long basePrice) {
        return new TicketProductView.SkuRule(
                skuId,
                productCode,
                skuId,
                name,
                "普通游客",
                basePrice,
                null,
                1,
                4,
                "singleTraveler",
                List.of("adult"),
                List.of(),
                true,
                true,
                null,
                "idCard",
                null,
                true,
                null,
                null,
                null,
                null
        );
    }

    private TicketInventoryDayView ticketInventoryDay(long price) {
        return new TicketInventoryDayView(
                "inv-1",
                "HKP-T-001",
                "sku_hkp_adult",
                "2026-10-01",
                price,
                100,
                0,
                0,
                100,
                0,
                "published",
                null,
                "onSale",
                null,
                "system",
                null
        );
    }

    private HotelProfileView hotelProfile() {
        return new HotelProfileView(
                "HTL-HKP-001",
                "银润锦江城堡酒店",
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
                List.of(),
                null,
                null,
                30,
                5,
                3,
                "published",
                List.of("miniProgram"),
                null,
                null,
                "system",
                null
        );
    }

    private HotelRoomView hotelRoom() {
        return new HotelRoomView(
                "RT-HKP-KING",
                "HTL-HKP-001",
                "room",
                "daily",
                "大床房",
                null,
                null,
                List.of(),
                null,
                null,
                "大床",
                null,
                2,
                0,
                2,
                1,
                null,
                null,
                List.of(),
                List.of(),
                1,
                List.of(new HotelSharedRecords.RatePlan(
                        "RP-HKP-STD",
                        "RT-HKP-KING",
                        "标准价",
                        "standard",
                        "daily",
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        59900L,
                        null,
                        10,
                        List.of(),
                        null,
                        null,
                        List.of(),
                        null,
                        null,
                        null,
                        null,
                        List.of(),
                        List.of("miniProgram"),
                        "ENABLED"
                )),
                List.of(),
                "published",
                List.of("miniProgram"),
                null,
                null,
                "system",
                null
        );
    }

    private HotelInventoryDayView hotelInventoryDay(long price) {
        return new HotelInventoryDayView(
                "inv-h-1",
                "HTL-HKP-001",
                "银润锦江城堡酒店",
                "RT-HKP-KING",
                "大床房",
                "RP-HKP-STD",
                "标准价",
                "2026-10-01",
                price,
                null,
                10,
                0,
                0,
                10,
                0,
                "onSale",
                false,
                false,
                false,
                null,
                null,
                null,
                "system",
                null
        );
    }

    private MallAdminRecords.ProductView mallProduct() {
        return mallProduct(List.of(
                mallSku("SKU-HKP-CUP-01", "红色", 2990L),
                mallSku("SKU-HKP-CUP-02", "粉色", 3490L)
        ));
    }

    private MallAdminRecords.ProductView mallProduct(List<MallAdminRecords.Sku> skus) {
        return new MallAdminRecords.ProductView(
                "SPU-HKP-CUP",
                "HKP-MALL-CUP",
                "HelloKitty保温杯",
                null,
                List.of(),
                "HelloKitty",
                "HelloKitty",
                "MCH-HKP-001",
                "HelloKitty乐园自营",
                "normal",
                "mall",
                null,
                null,
                null,
                List.of(),
                null,
                "onShelf",
                List.of("ready"),
                List.of("express"),
                List.of(),
                null,
                0,
                2990L,
                3490L,
                null,
                null,
                "onSale",
                null,
                null,
                "https://static.hkp.example/cup.png",
                List.of(),
                List.of(),
                null,
                null,
                null,
                null,
                Map.of(),
                4,
                null,
                true,
                true,
                null,
                List.of(),
                null,
                List.of(),
                List.of(),
                skus,
                null,
                List.of(),
                List.of(),
                List.of(),
                "published",
                List.of("miniProgram"),
                null,
                null,
                "system",
                null
        );
    }

    private MallAdminRecords.Sku mallSku(String skuId, String skuText, long price) {
        return new MallAdminRecords.Sku(
                skuId,
                skuId,
                Map.of(),
                skuText,
                null,
                price,
                null,
                null,
                100,
                100,
                0,
                0,
                0,
                null,
                null,
                null,
                null,
                null,
                null,
                "WH-HKP-01",
                "miniProgram",
                "onSale"
        );
    }
}
