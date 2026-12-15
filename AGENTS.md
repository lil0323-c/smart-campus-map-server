# AGENTS.md

本文件约束 AI 与开发者在仓库内的工作方式。与代码或 `pom.xml` 冲突时，以代码和构建文件为准。

## 项目概述

智慧校园记忆地图服务端：前后端分离的 JSON REST API，只负责接口与数据，不渲染页面、不托管前端静态资源。

分层地图（`src/main/java/com/foxl0323/smartcampus/`）：`controller` 只接参转发；`service` 承载业务逻辑；`mapper` 接口 + `resources/mapper/**/*.xml` 承载 SQL；`dto/<domain>/` 是接口出入参，按领域组织，请求侧后缀 `XxxRequest`、响应侧后缀 `XxxResponse`；`entity` 只映射表结构；`common`/`exception`/`security`/`config` 为横切能力。特性包（如 `ai/`）内聚该特性的 Service 与支撑组件，视为业务层的一部分，新建特性可效仿；Controller 仍只放 `controller/`。

## 构建与测试命令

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

**交付门槛**：任何改动交付前必须通过 `./mvnw test` 与 `./mvnw -DskipTests package`。失败就修到通过；无法修复时停下并报告失败原因，禁止跳过验证却声称改动已完成。

## 约定

- **提交与分支规范**：
  - Commit message 与 PR 标题遵循 Conventional Commits：`<type>(<scope>): <subject>`，`<scope>` 可选；`type` 用 `feat` / `fix` / `docs` / `refactor` / `perf` / `test` / `build` / `ci` / `chore` / `revert`；描述可用中文。
  - 分支从 `main` 创建，命名 `<prefix>/<kebab-case>`：`feature/` 新功能、`bugfix/` 修复缺陷、`hotfix/` 线上紧急修复、`chore/` 工程依赖、`docs/` 纯文档、`refactor/` 重构。保持短生命周期，不建 `develop` 或长期功能分支。
  - 合入 `main` 统一走 PR + Squash merge，PR 标题即最终提交信息。
  - agent 默认只做 PR 预填（`gh pr create --web --title ... --body ...` 打开预填页面，或给带参数的 `pull/new/<branch>` 链接）；开发者明确要求自动创建时可直接 `gh pr create`。PR 正文结构遵循 `.github/pull_request_template.md`。
  - rebase、merge 或从 `main` 建新分支前，先 `git fetch` 并将本地 `main` 快进到 `origin/main`，禁止基于过期基线操作。
- **分层**：业务逻辑只写在 Service，禁止 Controller 写业务逻辑或直接调用 Mapper；Entity 不得作为接口出入参，必须经请求/响应模型（Request/Response）与转换层；校验注解放请求模型上，Controller 用 `@Valid` 触发。
- **持久层只用 MyBatis XML**：SQL 写在 `src/main/resources/mapper/**/*.xml`，Mapper 接口只声明方法；不引入 MyBatis-Plus、JPA，也不引入 JSP/Thymeleaf 等服务端渲染。
- **表结构只通过 Flyway 变更**：新脚本放 `src/main/resources/db/migration/`，命名 `V{序号}__{描述}.sql`，只能追加新版本；迁移脚本与对应代码放在同一次提交。
- **数据库账号最小权限**：应用 datasource 用 `campus_app`，Flyway 用 `campus_migrator`，只读查询用 `campus_reader`；`campus_app` 不授予 DDL 和 `flyway_schema_history` 权限。
- **接口文档随代码同步**：新增或修改接口、请求/响应模型时补齐 `@Tag` / `@Operation` / `@Schema`，保证 `/v3/api-docs` 可被 Apifox 直接导入。Swagger UI 默认不打包；确需开启按 README 调整依赖与 `SWAGGER_UI_ENABLED`。
- **横切能力必须复用**：统一响应、分页、异常处理、鉴权、实体 → 响应模型转换、关联数据批量装配等能力落地后，业务代码必须复用或扩展现有实现，不得另起一套。
- **测试随逻辑同步**：新增或修改业务逻辑必须补充对应单元测试；测试不得依赖未提交的本地数据或手工状态。
- **配置分级**：通用配置写 `application.yml`；本机差异写 `application-local.yml`（已 gitignore）；生产差异走环境变量。新增配置项时同步更新 `application-local.yml.example` 与 README 相关说明。
- **依赖版本以 `pom.xml` 为唯一来源**：不在子模块或文档里重复版本号；升级 MyBatis Starter、springdoc 等与 Spring Boot 强绑定的依赖时，先核对官方兼容矩阵，禁止跨大版本混用。
- **日志用 SLF4J**：禁止 `System.out` / `printStackTrace`。

## 安全注意事项

以下均为违反即造成事故或不可逆后果的禁令。

- **禁止泄密**：禁止提交 `application-local.yml`、`.env`、证书/私钥（`*.pem`、`*.key`、`*.p12`、`*.jks`、`*.keystore`）、数据库密码或任何 API Token；日志不得输出密码、Token、验证码等敏感信息；禁止强行提交被 `.gitignore` 忽略的本地文件（确需提交，如离线构建的 Maven Wrapper jar，必须说明用途并单独评估）。
- **数据库不可逆操作**：禁止修改已执行的 Flyway 迁移脚本；禁止修改 `flyway_schema_history` 的结构或数据；DDL 只能通过新增迁移，禁止用 mysql/Navicat 手工执行 ALTER/DROP/CREATE。
- **防 SQL 注入**：MyBatis XML 中禁止用 `${}` 拼接用户输入，参数一律 `#{}` 绑定。
- **生产隔离**：AI 只允许连接本地/测试数据库，禁止使用生产数据库凭据；生产 DML 只能通过后台接口或经确认的脚本执行，并先备份；本地 DML 可执行，但必须先说明目标库、SQL 和影响范围。
- **Git 外发与历史**：日常开发中不自动触发 `git push` 与创建 PR；开发者明确要求 agent 处理时可以执行，推送前先列出待推送提交、远程仓库和目标分支；禁止对 `main` 强推或重写已发布历史。

## Agent skills

### Issue tracker

Issues and specs live as local markdown under `.scratch/<feature-slug>/`（已 gitignore，过程稿不入库；值得留存的决策提升到 `docs/adr/`）。See `docs/agents/issue-tracker.md`.

### Triage labels

Default canonical labels: `needs-triage` / `needs-info` / `ready-for-agent` / `ready-for-human` / `wontfix`. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context layout: `GLOSSARY.md` at repo root + `docs/adr/`. See `docs/agents/domain.md`.
