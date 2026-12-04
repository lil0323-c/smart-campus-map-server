package com.foxl0323.smartcampus.config;

import com.foxl0323.smartcampus.security.JwtProperties;
import com.foxl0323.smartcampus.security.RefreshCookieProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration
@EnableConfigurationProperties({JwtProperties.class, RefreshCookieProperties.class})
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public JwtEncoder jwtEncoder(JwtProperties properties) {
        JWKSource<SecurityContext> source = new ImmutableSecret<>(secretKey(properties));
        return new NimbusJwtEncoder(source);
    }

    @Bean
    public JwtDecoder jwtDecoder(JwtProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey(properties))
            .macAlgorithm(MacAlgorithm.HS256)
            .build();
        // 默认 JwtTimestampValidator 的时钟容忍为 60 秒，短 TTL 下等于白送 1 分钟；
        // 收紧为 5 秒，仅容忍客户端时钟的小偏移
        decoder.setJwtValidator(new JwtTimestampValidator(CLOCK_SKEW));
        return decoder;
    }

    /** exp/nbf 校验的时钟容忍窗口 */
    private static final Duration CLOCK_SKEW = Duration.ofSeconds(5);

    private SecretKey secretKey(JwtProperties properties) {
        byte[] bytes = properties.getSecret().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("app.security.jwt.secret 至少需要 32 字节");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }
}
