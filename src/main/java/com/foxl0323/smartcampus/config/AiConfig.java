package com.foxl0323.smartcampus.config;

import com.foxl0323.smartcampus.ai.AiProperties;
import com.foxl0323.smartcampus.ai.AiRateLimitProperties;
import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.util.StringUtils;

@Configuration
@EnableConfigurationProperties({AiProperties.class, AiRateLimitProperties.class})
public class AiConfig {

    /**
     * OpenAI 客户端单例（线程安全）。
     * 未配置 key 时用占位值保证 Bean 创建成功，调用前由 Service 拦截报「未配置」。
     */
    @Bean
    public OpenAIClient openAIClient(AiProperties properties) {
        String apiKey = StringUtils.hasText(properties.getApiKey())
            ? properties.getApiKey() : "sk-not-configured";
        return OpenAIOkHttpClient.builder()
            .apiKey(apiKey)
            .baseUrl(properties.getBaseUrl())
            .build();
    }

    /** SSE 流式输出的消费线程池：SDK 流为阻塞式迭代，必须离开 Web 线程执行 */
    @Bean
    public ThreadPoolTaskExecutor aiStreamExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("ai-stream-");
        executor.initialize();
        return executor;
    }

    /** SSE 心跳调度器：长时间无增量时发注释行保活，防代理/浏览器掐断静默连接 */
    @Bean
    public java.util.concurrent.ScheduledExecutorService aiSseHeartbeatScheduler() {
        return new java.util.concurrent.ScheduledThreadPoolExecutor(1, runnable -> {
            Thread thread = new Thread(runnable, "ai-sse-heartbeat");
            thread.setDaemon(true);
            return thread;
        });
    }
}
