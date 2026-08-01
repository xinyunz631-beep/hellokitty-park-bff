package com.example.hellokitty.thirdparty.client.zhiyoubao;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ZhiyoubaoShortLinkCodeImageServiceTest {

    @Test
    void parseScenicButtonsShouldExtractAllEntries() {
        String html = """
                <input type="hidden" id="numHidden" value="3">
                <div id="divHead">
                <div class="swiper-slide btn-scenic" data-id="4495268316"
                             data-gmcode="aWQ9MzMxN0CF4DQ3MjgxNiZ0eXBlPU9yZGVySW5mbyZjb2RlVHlwZT1nbQ==">2026年暑期套票二日成人票<p>凯蒂猫家园</p>
                        </div>
                <div class="swiper-slide btn-scenic" data-id="4495268416"
                             data-gmcode="aWQ9MzMxN0CF4DQ3MjgxNiZ0eXBlPU9yZGVySW5mbyZjb2RlVHlwZT1nbQ==">2026年暑期套票二日儿童票<p>凯蒂猫家园</p>
                        </div>
                <div class="swiper-slide btn-scenic" data-id="4495268516"
                             data-gmcode="aWQ9MzMxN0CF4DQ3MjgxNiZ0eXBlPU9yZGVySW5mbyZjb2RlVHlwZT1nbQ==">2026年暑期套票二日成人票A<p>凯蒂猫家园</p>
                        </div>
                </div>
                """;

        List<ZhiyoubaoShortLinkCodeImageService.ScenicButton> buttons =
                ZhiyoubaoShortLinkCodeImageService.parseScenicButtons(html);

        assertThat(buttons).hasSize(3);
        assertThat(buttons.get(0).orderDetailId()).isEqualTo("4495268316");
        assertThat(buttons.get(0).title()).contains("成人票");
        assertThat(buttons.get(1).title()).contains("儿童票");
        assertThat(buttons.get(2).title()).contains("成人票A");
    }
}
