package com.example.hellokitty.bff.mall;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class BffMallCartServiceTest {

    @Test
    void mallCartCacheTtlShouldBeSevenDays() throws Exception {
        Field field = BffMallCartService.class.getDeclaredField("CART_TTL");
        field.setAccessible(true);

        assertThat(field.get(null)).isEqualTo(Duration.ofDays(7));
    }
}
