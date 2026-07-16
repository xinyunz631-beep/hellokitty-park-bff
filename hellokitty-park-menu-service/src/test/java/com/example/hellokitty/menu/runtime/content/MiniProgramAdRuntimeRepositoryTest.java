package com.example.hellokitty.menu.runtime.content;

import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.menu.mapper.MiniProgramAdRuntimeMapper;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MiniProgramAdRuntimeRepositoryTest {

    @Test
    void visibleSlotAdsShouldExposeLiveLikeCountInJumpPath() {
        MiniProgramAdRuntimeMapper mapper = mock(MiniProgramAdRuntimeMapper.class);
        MiniProgramAdRuntimeRepository repository = new MiniProgramAdRuntimeRepository(
                mapper,
                JsonMapper.builder().findAndAddModules().build()
        );
        when(mapper.findVisibleSlotRow("index_hot_project")).thenReturn(slotRow());
        when(mapper.findVisibleAdRowsBySlotCode("index_hot_project")).thenReturn(List.of(adRow(
                "/pkg-ticket/pages/park-detail/index?adNo=AD001&legacyType=facility&likeCount=26810"
        )));
        when(mapper.countAdLikes("AD001")).thenReturn(1L);

        List<MiniProgramAdView> ads = repository.findVisibleSlotAds("index_hot_project");

        assertThat(ads).singleElement().satisfies(ad -> {
            assertThat(ad.jumpTarget()).contains("likeCount=26811");
            assertThat(ad.jumpPath()).contains("likeCount=26811");
            assertThat(ad.backgroundImage()).isEqualTo("https://cdn.example.com/rafting-background.jpg");
            assertThat(ad.materialImage()).isEqualTo("https://cdn.example.com/rafting-material.jpg");
            assertThat(ad.iconImage()).isEqualTo("https://cdn.example.com/rafting-icon.jpg");
            assertThat(ad.adName()).isEqualTo("运营 Happy Rafting");
            assertThat(ad.title()).isEqualTo("Happy Rafting");
        });
        verify(mapper).countAdLikes("AD001");
    }

    @Test
    void upsertAdShouldPreserveExistingDedicatedImagesWhenSlotDisablesField() {
        MiniProgramAdRuntimeMapper mapper = mock(MiniProgramAdRuntimeMapper.class);
        MiniProgramAdRuntimeRepository repository = new MiniProgramAdRuntimeRepository(
                mapper,
                JsonMapper.builder().findAndAddModules().build()
        );
        String fieldConfig = "{\"enabledFields\":[\"title\",\"materialImage\",\"jumpConfig\"],\"imageRules\":{\"materialImage\":{\"showName\":\"内容图\"}}}";
        when(mapper.findSlotRowByIdentity("index_play_life")).thenReturn(slotRow("index_play_life", fieldConfig));
        MiniProgramAdRuntimeMapper.AdRow existingAd = adRow(
                null,
                "https://cdn.example.com/old-head.jpg",
                "https://cdn.example.com/old-card.jpg",
                "https://cdn.example.com/old-icon.jpg"
        );
        when(mapper.findAdRowByIdentity("AD001")).thenReturn(existingAd, existingAd);

        repository.upsertAd(
                "AD001",
                null,
                null,
                "运营餐饮详情",
                "index",
                null,
                "index_play_life",
                "端侧餐饮详情",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "https://cdn.example.com/new-card.jpg",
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

        verify(mapper).upsertAd(
                eq("AD001"),
                eq("index"),
                eq("index_play_life"),
                eq("运营餐饮详情"),
                eq("端侧餐饮详情"),
                isNull(),
                isNull(),
                isNull(),
                eq("https://cdn.example.com/new-card.jpg"),
                eq("https://cdn.example.com/new-card.jpg"),
                eq("https://cdn.example.com/old-head.jpg"),
                eq("https://cdn.example.com/new-card.jpg"),
                eq("https://cdn.example.com/old-icon.jpg"),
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
    }

    private MiniProgramAdRuntimeMapper.SlotRow slotRow() {
        return slotRow("index_hot_project", null);
    }

    private MiniProgramAdRuntimeMapper.SlotRow slotRow(String slotCode, String fieldConfig) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-29T10:00:00+08:00");
        return new MiniProgramAdRuntimeMapper.SlotRow(
                "SLOT001",
                "SLOT_NO_001",
                "index",
                "index",
                slotCode,
                "Hot Project",
                fieldConfig,
                1,
                "ENABLED",
                null,
                "system",
                "system",
                now,
                now
        );
    }

    private MiniProgramAdRuntimeMapper.AdRow adRow(String jumpTarget) {
        return adRow(
                jumpTarget,
                "https://cdn.example.com/rafting-background.jpg",
                "https://cdn.example.com/rafting-material.jpg",
                "https://cdn.example.com/rafting-icon.jpg"
        );
    }

    private MiniProgramAdRuntimeMapper.AdRow adRow(String jumpTarget, String backgroundImage, String materialImage, String iconImage) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-29T10:00:00+08:00");
        return new MiniProgramAdRuntimeMapper.AdRow(
                "AD_ROW_001",
                "AD001",
                "index",
                "PAGE001",
                "index",
                "index_hot_project",
                "SLOT001",
                "Hot Project",
                "运营 Happy Rafting",
                "Happy Rafting",
                "Happy Rafting",
                "Open status follows on-site notices",
                "<p>Detail</p>",
                "https://cdn.example.com/rafting.jpg",
                null,
                backgroundImage,
                materialImage,
                iconImage,
                "currentMiniProgram",
                jumpTarget,
                null,
                1,
                "ENABLED",
                null,
                null,
                null,
                "system",
                "system",
                now,
                now
        );
    }
}
