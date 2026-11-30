package com.foxl0323.smartcampus.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.ToStringSerializer;

@Configuration
public class JacksonConfig {

    /**
     * 全局把 Long 类型 ID 序列化为字符串，避免前端 JS 精度丢失。
     * 只处理包装类型 Long，不处理原始 long，分页总数等仍为数字。
     */
    @Bean
    public JsonMapperBuilderCustomizer longAsStringCustomizer() {
        SimpleModule module = new SimpleModule();
        module.addSerializer(Long.class, ToStringSerializer.instance);
        return builder -> builder.addModule(module);
    }
}
