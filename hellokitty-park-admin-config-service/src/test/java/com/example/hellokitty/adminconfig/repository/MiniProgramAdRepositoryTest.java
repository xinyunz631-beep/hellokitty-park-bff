package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.mapper.MiniProgramAdMapper;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MiniProgramAdRepositoryTest {

    private final MiniProgramAdMapper mapper = mock(MiniProgramAdMapper.class);

    private final MiniProgramAdRepository repository = new MiniProgramAdRepository(
            mapper,
            JsonMapper.builder().findAndAddModules().build()
    );

    @Test
    void upsertAdShouldAdaptRichTextForMiniProgramBeforeSaving() {
        when(mapper.findSlotRowByIdentity("index_play_life")).thenReturn(slotRow());
        when(mapper.findPageRowByIdentity("index")).thenReturn(pageRow());
        when(mapper.findAdRowByIdentity("AD001")).thenReturn(null, adRow("<p>detail</p>"));
        String richText = """
                <p style="font-size: 32px; white-space: nowrap;">乐园六大区域都设有主题餐厅</p>
                <table style="width: 760px"><tbody><tr>
                <td style="width: 420px"><img src="https://static.example.com/castle.jpg" style="width: 420px; height: 260px"></td>
                <td><h2>城堡餐厅</h2><p>粉色城堡，满满都是爱。</p></td>
                </tr></tbody></table>
                """;

        repository.upsertAd(
                null,
                "AD001",
                null,
                "运营餐饮详情",
                "index",
                null,
                "index_play_life",
                "端侧餐饮详情",
                null,
                null,
                null,
                richText,
                null,
                null,
                null,
                null,
                null,
                null,
                "currentMiniProgram",
                null,
                null,
                null,
                null,
                null,
                null,
                1,
                "enabled",
                null,
                null,
                null,
                "tester"
        );

        org.mockito.ArgumentCaptor<String> richTextCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(mapper).upsertAd(
                eq("AD001"),
                eq("index"),
                eq("index_play_life"),
                eq("运营餐饮详情"),
                eq("端侧餐饮详情"),
                isNull(),
                isNull(),
                richTextCaptor.capture(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq("currentMiniProgram"),
                isNull(),
                isNull(),
                eq(1),
                eq("ENABLED"),
                isNull(),
                isNull(),
                isNull(),
                eq("tester"),
                eq("tester"),
                any(OffsetDateTime.class)
        );
        assertThat(richTextCaptor.getValue())
                .contains("data-hkp-mini-program-fit=\"true\"")
                .contains("max-width: 100%")
                .contains("overflow-wrap: break-word")
                .contains("white-space: normal")
                .contains("table-layout: fixed")
                .contains("width: 100%")
                .contains("height: auto");
    }

    @Test
    void adViewShouldExposeDedicatedImageFields() {
        when(mapper.findAdRowByIdentity("AD001")).thenReturn(adRowWithImages(
                "https://cdn.example.com/detail-head.jpg",
                "https://cdn.example.com/card.jpg",
                "https://cdn.example.com/icon.jpg"
        ));

        var ad = repository.findAd("AD001").orElseThrow();

        assertThat(ad.backgroundImage()).isEqualTo("https://cdn.example.com/detail-head.jpg");
        assertThat(ad.materialImage()).isEqualTo("https://cdn.example.com/card.jpg");
        assertThat(ad.iconImage()).isEqualTo("https://cdn.example.com/icon.jpg");
        assertThat(ad.adName()).isEqualTo("运营餐饮详情");
        assertThat(ad.title()).isEqualTo("餐饮详情");
    }

    private MiniProgramAdMapper.PageRow pageRow() {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-29T10:00:00+08:00");
        return new MiniProgramAdMapper.PageRow(
                "PAGE001",
                "MP_PAGE_index",
                "index",
                "首页",
                null,
                1,
                "ENABLED",
                null,
                "system",
                "system",
                now,
                now
        );
    }

    private MiniProgramAdMapper.SlotRow slotRow() {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-29T10:00:00+08:00");
        return new MiniProgramAdMapper.SlotRow(
                "SLOT001",
                "MP_SLOT_index_play_life",
                "index",
                "首页",
                "index_play_life",
                "吃喝玩乐",
                null,
                1,
                "ENABLED",
                null,
                "system",
                "system",
                now,
                now
        );
    }

    private MiniProgramAdMapper.AdRow adRow(String richText) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-29T10:00:00+08:00");
        return new MiniProgramAdMapper.AdRow(
                "AD_ROW_001",
                "AD001",
                "index",
                "PAGE001",
                "首页",
                "index_play_life",
                "SLOT001",
                "吃喝玩乐",
                "运营餐饮详情",
                "餐饮详情",
                null,
                null,
                richText,
                null,
                null,
                null,
                null,
                null,
                "currentMiniProgram",
                null,
                null,
                1,
                "ENABLED",
                null,
                null,
                null,
                "tester",
                "tester",
                now,
                now
        );
    }

    private MiniProgramAdMapper.AdRow adRowWithImages(String backgroundImage, String materialImage, String iconImage) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-29T10:00:00+08:00");
        return new MiniProgramAdMapper.AdRow(
                "AD_ROW_001",
                "AD001",
                "index",
                "PAGE001",
                "首页",
                "index_play_life",
                "SLOT001",
                "吃喝玩乐",
                "运营餐饮详情",
                "餐饮详情",
                null,
                null,
                "<p>detail</p>",
                "https://cdn.example.com/legacy-image.jpg",
                "https://cdn.example.com/legacy-mobile.jpg",
                backgroundImage,
                materialImage,
                iconImage,
                "currentMiniProgram",
                null,
                null,
                1,
                "ENABLED",
                null,
                null,
                null,
                "tester",
                "tester",
                now,
                now
        );
    }
}
