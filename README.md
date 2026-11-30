# smart-campus-map-server

智慧校园记忆地图服务端，前后端分离的 REST API，基于 **Spring Boot + MyBatis（XML）**。

## 技术栈

- Java 17+
- Spring Boot + Spring MVC
- MyBatis（XML 映射）
- MySQL 8
- Flyway
- springdoc-openapi（OpenAPI JSON，供 Apifox 导入）
- Spring Boot Actuator
- Maven

依赖版本以 `pom.xml` 为准。

## 版本兼容约束

- **MyBatis Spring Boot Starter 与 Spring Boot 大版本对齐**：
  - Boot 3.2–3.5 → starter 3.0.x
  - Boot 4.0 → starter 4.0.x
  - Boot 4.1 → starter 4.1.x
  - 不要跨大版本混用。
- **springdoc 与 Spring Boot 大版本对齐**：Boot 3.x → springdoc 2.x；Boot 4.x → springdoc 3.x。
- **Boot 4 起 starter 改名**：`spring-boot-starter-web` → `spring-boot-starter-webmvc`；`spring-boot-starter-aop` → `spring-boot-starter-aspectj`。
- **Boot 4 默认 Jackson 3**：自定义序列化使用 `JsonMapper` / `tools.jackson` API；`@JsonProperty` 等注解仍在 `com.fasterxml.jackson.annotation`。
- **Boot 4 测试模块拆分**：使用 `@WebMvcTest` 时需额外引入 `spring-boot-starter-webmvc-test`。
- **Java 17 为最低版本**。

版本依据：

- MyBatis Starter 兼容矩阵：<https://mybatis.org/spring-boot-starter/mybatis-spring-boot-autoconfigure/index.html>
- Spring Boot 系统要求：<https://docs.spring.io/spring-boot/system-requirements.html>
- springdoc 兼容矩阵：<https://springdoc.org/>
- Spring 对 Jackson 3 的支持说明：<https://spring.io/blog/2025/10/07/introducing-jackson-3-support-in-spring>

## 本地启动

1. 复制配置模板并填写本地数据库密码：

   ```bash
   cp src/main/resources/application-local.yml.example src/main/resources/application-local.yml
   ```

2. 启动：

   ```bash
   mvn spring-boot:run -Dspring-boot.run.profiles=local
   ```

   或使用 Maven Wrapper：

   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
   ```

3. 默认端口：`http://localhost:8080`。
4. 健康检查：`http://localhost:8080/actuator/health`。

## 接口文档（Apifox）

- 设置 `API_DOCS_ENABLED=true` 后，OpenAPI JSON 地址：`http://localhost:8080/v3/api-docs`。
- Apifox：「导入数据」→ OpenAPI → URL，填入上述地址；建议使用定时导入 + 智能合并。
- 注解约定：Controller 类加 `@Tag`，方法加 `@Operation`，DTO/VO 字段加 `@Schema`。
- 生产环境设置 `API_DOCS_ENABLED=false`，或通过 Nginx 限制 `/v3/api-docs` 仅内网可访问。
- 如需浏览器调试页面：将 `springdoc-openapi-starter-webmvc-api` 换成 `springdoc-openapi-starter-webmvc-ui`，并设置 `SWAGGER_UI_ENABLED=true`。
- 如果 Apifox 对 OpenAPI 3.1 导入不完整，可设置 `springdoc.api-docs.version=openapi-3-0` 输出 3.0。

## 构建

```bash
mvn -DskipTests package
# 或
./mvnw -DskipTests package
```
