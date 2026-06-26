package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.auth.AdminConsoleCaptchaResponse;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminConsoleCaptchaServiceTest {

    @Test
    void captchaShouldBeStoredInRedisAndVerifiedByAnotherServiceInstance() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        AtomicReference<String> storedKey = new AtomicReference<>();
        AtomicReference<String> storedCode = new AtomicReference<>();
        ArgumentCaptor<Duration> ttlCaptor = ArgumentCaptor.forClass(Duration.class);
        org.mockito.Mockito.doAnswer(invocation -> {
            storedKey.set(invocation.getArgument(0));
            storedCode.set(invocation.getArgument(1));
            return null;
        }).when(valueOperations).set(any(String.class), any(String.class), ttlCaptor.capture());

        AdminConsoleCaptchaService generator = new AdminConsoleCaptchaService(redisTemplate);
        AdminConsoleCaptchaResponse response = generator.generate();

        assertThat(response.captchaKey()).isNotBlank();
        assertThat(response.expiresIn()).isEqualTo(300);
        assertThat(storedKey.get()).isEqualTo("hellokitty:admin-config:auth:captcha:" + response.captchaKey());
        assertThat(storedCode.get()).hasSize(4);
        assertThat(ttlCaptor.getValue()).isEqualTo(Duration.ofMinutes(5));

        when(valueOperations.getAndDelete(storedKey.get())).thenReturn(storedCode.get());

        AdminConsoleCaptchaService verifier = new AdminConsoleCaptchaService(redisTemplate);
        verifier.verify(response.captchaKey(), " " + storedCode.get().toLowerCase() + " ");

        verify(valueOperations).getAndDelete(storedKey.get());
    }

    @Test
    void verifyShouldTreatMissingRedisChallengeAsExpired() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.getAndDelete("hellokitty:admin-config:auth:captcha:missing")).thenReturn(null);

        AdminConsoleCaptchaService service = new AdminConsoleCaptchaService(redisTemplate);

        assertThatThrownBy(() -> service.verify("missing", "RKT7"))
                .isInstanceOf(BizException.class)
                .hasMessage("图形验证码已过期，请刷新后重试");
    }
}
