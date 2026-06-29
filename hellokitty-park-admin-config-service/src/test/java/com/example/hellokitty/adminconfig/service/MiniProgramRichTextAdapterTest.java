package com.example.hellokitty.adminconfig.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MiniProgramRichTextAdapterTest {

    @Test
    void adaptShouldBeIdempotentWhenSavedRepeatedly() {
        String adapted = MiniProgramRichTextAdapter.adapt("<img src=\"https://static.example.com/castle.jpg\">");

        assertThat(MiniProgramRichTextAdapter.adapt(adapted)).isEqualTo(adapted);
        assertThat(count(adapted, "data-hkp-mini-program-fit")).isEqualTo(1);
    }

    private int count(String value, String keyword) {
        int count = 0;
        int index = value.indexOf(keyword);
        while (index >= 0) {
            count++;
            index = value.indexOf(keyword, index + keyword.length());
        }
        return count;
    }
}
