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

## 目录结构

代码按以下分层组织：

```
src/main/java/com/foxl0323/smartcampus/
  common/         统一响应、分页、通用模型
  config/         Spring / MyBatis / Jackson / CORS 等配置
  controller/     HTTP 入口：参数接收、校验、调用 Service、封装响应
  service/        业务接口
    impl/         业务实现与事务边界
  ai/             特性包示例：AI 对话的 Service、配置与支撑组件内聚一处（后续特性可效仿）
  mapper/         MyBatis Mapper 接口
  entity/         数据库表映射
  dto/<domain>/   接口出入参模型：请求侧后缀 Request、响应侧后缀 Response
  enums/          枚举与状态码
  exception/      业务异常与全局异常处理
  security/       鉴权注解、切面、当前用户、Token
  converter/      实体 → 响应模型转换
  support/        跨实体装配、关联数据批量加载
  client/         外部服务客户端
  util/           无状态工具类

src/main/resources/
  mapper/<domain>/*.xml   MyBatis SQL 映射
  db/migration/           Flyway 迁移脚本
  application.yml         通用配置
  application-local.yml.example  本地配置模板
```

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

前置条件：JDK 17、本机 MySQL 8.x。

1. 确认本机 MySQL 已启动。Homebrew 示例：

   ```bash
   brew services start mysql@8.4
   ```

   默认连接 `localhost:3306` 的 `campus_memory_map` 库；连接串带 `createDatabaseIfNotExist=true`，首次启动会自动建库。如端口或库名不同，请同步修改 `application-local.yml` 的 `url`。

2. 复制配置模板并填写本机 MySQL 账号：

   ```bash
   cp src/main/resources/application-local.yml.example src/main/resources/application-local.yml
   ```

   应用使用 `campus_app`，Flyway 使用 `campus_migrator`；账号需按 `docs/database.md` 第 9 节预先创建。

3. 启动：

   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
   ```

4. 默认端口：`http://localhost:8080`。
5. 健康检查：`http://localhost:8080/actuator/health`。

### IntelliJ IDEA 启动

IDEA 直接运行启动类时，必须手动激活 `local` profile，否则会使用 `application.yml` 中的默认数据源，出现 `Access denied for user 'root'@'localhost' (using password: NO)`。

打开：

```text
Run → Edit Configurations → SmartCampusMapServerApplication
```

任选一种方式：

- **Active profiles** 填 `local`；
- **VM options** 填 `-Dspring.profiles.active=local`；
- **Environment variables** 添加 `SPRING_PROFILES_ACTIVE=local`。

启动成功后日志应出现：

```text
The following 1 profile is active: "local"
```

不要把 `spring.profiles.active: local` 写进 `application.yml`，避免生产环境误加载本地配置。

## 认证配置

- `JWT_SECRET`：JWT 签名密钥，至少 32 字节；生产环境必须通过环境变量设置；
- `JWT_ACCESS_TOKEN_TTL` / `JWT_REFRESH_TOKEN_TTL`：访问令牌与刷新令牌有效期；
- local profile 会根据 `app.security.default-admin` 创建默认超级管理员，生产环境不会执行；首次启动前请替换模板中的占位密码，登录后尽快修改；
- 当前版本只支持用户名密码登录，暂不支持邮箱/短信找回密码。

## AI 对话配置

AI 校园向导通过 OpenAI 兼容协议接入大模型（默认端点为 DeepSeek），全部通过环境变量配置；各参数的默认值以 `application.yml` 为唯一来源，此处不重复：

- `OPENAI_API_KEY`：模型 API Key，必须配置，未配置时对话接口报「AI 服务未配置 API Key」；
- `OPENAI_BASE_URL` / `OPENAI_MODEL`：兼容端点与模型名；切换通义/Kimi/智谱等只需改这两项与 Key；
- `OPENAI_MAX_TOKENS`：单次回复最大 token 数（成本控制）；
- `OPENAI_HISTORY_LIMIT`：拼上下文时携带的历史消息条数上限（条数截断）；
- `OPENAI_SYSTEM_PROMPT`：系统提示词（助手人设）；
- `AI_SSE_HEARTBEAT_SECONDS`：SSE 心跳间隔秒数（防代理掐断静默连接）；
- `AI_RATE_LIMIT_PER_MINUTE` / `AI_RATE_LIMIT_DAILY_REQUESTS` / `AI_RATE_LIMIT_DAILY_TOKENS`：突发限流与每日次数、token 配额。

已知局限：突发限流是单机内存实现，重启清零、多实例不共享；每日配额先校验后调用，非原子扣减，同一用户并发请求存在轻微超配窗口——当前单实例低并发场景可接受，需要严格配额时改数据库原子计数或 Redis 方案。

## 接口文档（Apifox）

- 设置 `API_DOCS_ENABLED=true` 后，OpenAPI JSON 地址：`http://localhost:8080/v3/api-docs`。
- Apifox：「导入数据」→ OpenAPI → URL，填入上述地址；建议使用定时导入 + 智能合并。
- 注解约定：Controller 类加 `@Tag`，方法加 `@Operation`，请求/响应模型字段加 `@Schema`。
- 生产环境设置 `API_DOCS_ENABLED=false`，或通过 Nginx 限制 `/v3/api-docs` 仅内网可访问。
- 如需浏览器调试页面：将 `springdoc-openapi-starter-webmvc-api` 换成 `springdoc-openapi-starter-webmvc-ui`，并设置 `SWAGGER_UI_ENABLED=true`。
- 如果 Apifox 对 OpenAPI 3.1 导入不完整，可设置 `springdoc.api-docs.version=openapi-3-0` 输出 3.0。
- 完整操作步骤见 [docs/apifox.md](docs/apifox.md)。

## 接口约定

统一响应、分页、错误码、ID 与时间规则见 [docs/api-conventions.md](docs/api-conventions.md)。

## 部署

上线前逐项核对 [docs/deployment-checklist.md](docs/deployment-checklist.md)，全部确认后再发布。

## 构建

```bash
mvn -DskipTests package
# 或
./mvnw -DskipTests package
```
