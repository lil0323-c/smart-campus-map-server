package com.foxl0323.smartcampus.ai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BurstRateLimiterTest {

    private final BurstRateLimiter limiter = new BurstRateLimiter();

    @Test
    void allowsUpToLimitThenRejects() {
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire(1L, 5)).as("第 %d 次请求", i + 1).isTrue();
        }
        assertThat(limiter.tryAcquire(1L, 5)).isFalse();
        // 被拒绝的请求不占用配额，窗口内持续拒绝
        assertThat(limiter.tryAcquire(1L, 5)).isFalse();
    }

    @Test
    void windowIsIndependentPerUser() {
        for (int i = 0; i < 3; i++) {
            limiter.tryAcquire(1L, 3);
        }
        assertThat(limiter.tryAcquire(1L, 3)).isFalse();
        // 其他用户不受用户 1 的窗口影响
        assertThat(limiter.tryAcquire(2L, 3)).isTrue();
    }
}
