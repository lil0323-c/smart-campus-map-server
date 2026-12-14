package com.foxl0323.smartcampus.ai;

import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * AI 对话限流配置。第一层突发限流为单机内存实现（重启清零、多实例不共享，
 * 未来可换 Redis）；第二层每日配额基于 ai_chat_usage 表持久化统计。
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.ai.rate-limit")
public class AiRateLimitProperties {

    /** 突发限流：每用户每分钟最大请求次数 */
    @Positive
    private int perMinute = 10;

    /** 每日配额：每用户每日最大调用次数 */
    @Positive
    private int dailyRequests = 200;

    /** 每日配额：每用户每日最大 token 总消耗（输入+输出） */
    @Positive
    private long dailyTokens = 100_000;
}
