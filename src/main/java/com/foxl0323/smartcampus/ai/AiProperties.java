package com.foxl0323.smartcampus.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * AI 对话配置。base-url 指向 OpenAI 兼容端点（默认 DeepSeek），
 * 切换供应商只需改 base-url/api-key/model 三个配置。
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.ai.openai")
public class AiProperties {

    /** API Key，环境变量注入，不入库；为空时接口报「未配置」 */
    private String apiKey;

    /** OpenAI 兼容端点地址，默认 DeepSeek；可切换通义/Kimi/智谱等 */
    @NotBlank
    private String baseUrl = "https://api.deepseek.com/v1";

    /** 默认模型 */
    @NotBlank
    private String model = "deepseek-chat";

    /** 单次回复的最大 token 数，成本控制 */
    @Positive
    private long maxTokens = 1024;

    /** 拼上下文时最多携带的历史消息条数（条数截断，防成本失控） */
    @Positive
    private int historyLimit = 20;

    /** 系统提示词，定义助手人设；为空则不注入 */
    private String systemPrompt = "你是智慧校园地图的 AI 助手，帮助师生解答校园设施、地点与使用相关的问题，回答简洁友好。";

    /** SSE 心跳间隔（秒）：长时间无增量时发注释行保活，防代理掐断静默连接 */
    @Positive
    private int sseHeartbeatSeconds = 15;
}
