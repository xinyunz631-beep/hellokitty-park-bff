package com.example.hellokitty.menu.runtime.content;

import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.menu.mapper.MiniProgramAdRuntimeMapper;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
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
        });
        verify(mapper).countAdLikes("AD001");
    }

    private MiniProgramAdRuntimeMapper.SlotRow slotRow() {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-29T10:00:00+08:00");
        return new MiniProgramAdRuntimeMapper.SlotRow(
                "SLOT001",
                "SLOT_NO_001",
                "index",
                "index",
                "index_hot_project",
                "Hot Project",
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

    private MiniProgramAdRuntimeMapper.AdRow adRow(String jumpTarget) {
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
                "Happy Rafting",
                "Happy Rafting",
                "Open status follows on-site notices",
                "<p>Detail</p>",
                "https://cdn.example.com/rafting.jpg",
                null,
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
