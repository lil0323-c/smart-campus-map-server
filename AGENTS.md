# AGENTS.md

本文件约束 AI 与开发者在仓库内的工作方式。与代码或 `pom.xml` 冲突时，以代码和构建文件为准。

## 项目概述

智慧校园记忆地图服务端：前后端分离的 JSON REST API，只负责接口与数据，不渲染页面、不托管前端静态资源。

## 命令与验证

```bash
# 首次本地运行：确认本机 MySQL 已启动，并复制应用配置模板
cp src/main/resources/application-local.yml.example src/main/resources/application-local.yml
# 填入本机 MySQL 密码

# 本地启动
./mvnw spring-boot:run -Dspring-boot.run.profiles=local

# 运行测试
./mvnw test

# 打包（跳过测试）
./mvnw -DskipTests package
```

启动后验证：

```bash
# 健康检查
curl -fsS http://localhost:8080/actuator/health

# OpenAPI JSON（需 API_DOCS_ENABLED=true）
curl -fsS http://localhost:8080/v3/api-docs > /dev/null
```

交付任何改动前，至少执行 `./mvnw test` 与 `./mvnw -DskipTests package`。

## 约定

- **提交与分支规范**：
  - Commit message 与 PR 标题遵循 Conventional Commits：`<type>(<scope>): <subject>`，其中 `<scope>` 可选（也可写成 `<type>: <subject>`）；`type` 使用 `feat` / `fix` / `docs` / `refactor` / `perf` / `test` / `build` / `ci` / `chore` / `revert`；描述可用中文。
  - 分支从 `main` 创建，命名 `<prefix>/<kebab-case>`（全词前缀 + 短横线描述）：`feature/` 新功能、`bugfix/` 修复缺陷、`hotfix/` 线上紧急修复、`chore/` 工程依赖、`docs/` 纯文档、`refactor/` 重构；如 `feature/schema-v1`、`bugfix/login-token`、`chore/ci`。分支前缀与 commit 的 `feat`/`fix` 等 type 不同。保持短生命周期，不建 `develop` 或长期功能分支。
  - 合入 `main` 统一走 PR + Squash merge，PR 标题即最终提交信息；合并后删除分支。
- **持久层只用 MyBatis XML**：SQL 写在 `src/main/resources/mapper/**/*.xml`，Mapper 接口只声明方法。不要引入 MyBatis-Plus 或 JPA。
- **表结构只通过 Flyway 变更**：新脚本放在 `src/main/resources/db/migration/`，命名 `V{序号}__{描述}.sql`；已执行的迁移不得修改，只能追加新版本；迁移脚本与对应代码放在同一次提交。
- **数据库操作分级**：DDL 只能走 Flyway；本地 DML 可直接改测试数据，执行前说明目标库、SQL 和影响范围；生产 DML 必须通过后台接口或经确认的脚本，并先备份；`flyway_schema_history` 只由 Flyway 维护。
- **数据库账号最小权限**：应用 datasource 使用 `campus_app`，Flyway 使用独立 `campus_migrator`，只读查询使用 `campus_reader`；`campus_app` 不授予 DDL 和 `flyway_schema_history` 权限。AI 与开发只使用本地/测试凭据，不接触生产写账号。
- **接口文档随代码同步**：新增或修改接口、DTO、VO 时，补齐 `@Tag` / `@Operation` / `@Schema`，保证 `/v3/api-docs` 可被 Apifox 直接导入。Swagger UI 默认不打包；确需开启时按 README 调整依赖与 `SWAGGER_UI_ENABLED`，不要默认打开。
- **横切能力必须复用**：统一响应、分页、异常处理、鉴权、实体 → VO 转换、关联数据批量装配等能力落地后，业务代码必须复用或扩展现有实现，不得另起一套。
- **测试随逻辑同步**：新增或修改业务逻辑时补充对应单元测试；测试不得依赖未提交的本地数据或手工状态。
- **配置分级**：通用配置写 `application.yml`；本机差异写 `application-local.yml`（已忽略）；生产差异走环境变量。新增配置项时同步更新 `application-local.yml.example` 与 README 中的相关说明。
- **依赖版本以 `pom.xml` 为唯一来源**：不要在子模块或文档里重复版本号；升级 MyBatis Starter、springdoc 等与 Spring Boot 强绑定的依赖时，先核对官方兼容矩阵，禁止跨大版本混用。
- **请求与响应模型分离**：校验注解放在请求模型上，Controller 使用 `@Valid`；数据库实体不得直接作为接口出入参。

## 红线

- 禁止提交 `application-local.yml`、`.env`、证书/私钥（`*.pem`、`*.key`、`*.p12`、`*.jks`、`*.keystore`）、数据库密码或任何 API Token。
- 禁止修改已执行的 Flyway 迁移脚本；DDL 只能通过新增迁移，禁止用 mysql/Navicat 手工执行 ALTER/DROP/CREATE。
- 禁止修改 `flyway_schema_history` 的结构或数据。
- AI 只允许连接本地/测试数据库，禁止使用生产数据库凭据。
- 本地 DML 可执行，但必须先说明目标库、SQL 和影响范围；生产 DML 只能通过接口或经确认的脚本。
- AI 的数据库命令受 `.claude/settings.json` hooks 限制，禁止尝试绕过。
- 禁止在 Controller 写业务逻辑，禁止 Controller 直接调用 Mapper。
- 禁止把 Entity 直接作为接口出入参；必须经过 DTO / VO 与转换层。
- 禁止引入 MyBatis-Plus、JPA、JSP/Thymeleaf 等服务端渲染或 ORM 方案。
- 禁止在 MyBatis XML 中用 `${}` 拼接用户输入；参数一律使用 `#{}` 绑定。
- 禁止使用 `System.out` / `printStackTrace`；日志使用 SLF4J，且不得输出密码、Token、验证码等敏感信息。
- 禁止跨大版本混用 MyBatis Starter、springdoc 与 Spring Boot。
- 禁止强行提交被 `.gitignore` 忽略的本地文件；确需提交（如离线构建的 Maven Wrapper jar）必须说明用途并单独评估。
- 禁止将不符合 Conventional Commits 的提交，或不符合 `<prefix>/<kebab-case>` 命名规范（`feature` / `bugfix` / `hotfix` / `chore` / `docs` / `refactor`）的分支合入 `main`。
- 未经开发者明确确认，禁止执行 `git push`；推送前先列出待推送提交、远程仓库和目标分支。
- 禁止对 `main` 强推或重写已发布历史。
- 未执行测试与构建，不得声称改动已完成。
