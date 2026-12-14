# 数据库设计

## 1. 基线

- MySQL 8.4，InnoDB；
- 字符集 `utf8mb4`，排序规则 `utf8mb4_0900_ai_ci`；
- 表结构由 Flyway 管理，禁止手工改表；
- 单库单应用，不使用跨库查询、触发器、存储过程。

## 2. 命名规则

### 2.1 领域前缀

所有表必须使用已登记的领域前缀，新增前缀必须先更新本文档。

| 前缀 | 范围 | 示例 |
|---|---|---|
| `auth_` | 账号与认证 | `auth_user`、`auth_session`、`auth_verification_code` |
| `campus_` | 校园主数据 | `campus_location`、`campus_location_image`、`campus_tag`、`campus_announcement` |
| `memory_` | 记忆与 UGC | `memory`、`memory_image`、`memory_tag`、`memory_draft`、`memory_comment`、`memory_like`、`memory_favorite`、`memory_comment_like` |
| `ai_chat_` | AI 对话 | `ai_chat_session`、`ai_chat_message`、`ai_chat_usage` |

表名规则：

- 全小写、snake_case、单数；
- 根实体：`<前缀>_<实体>`；
- 子表：`<前缀>_<父实体>_<子实体>`；
- 关联表：`<前缀>_<实体A>_<实体B>`；
- 禁止使用未登记的前缀，禁止使用保留字作为表名。

### 2.2 字段、索引、外键

- 字段：snake_case；外键字段 `<实体>_id`；
- 主键统一 `id`；
- 唯一键：`uk_<表名>_<字段>`；
- 普通索引：`idx_<表名>_<字段>`；
- 外键：`fk_<子表>_<父表>`；
- 所有表、字段必须有中文 `COMMENT`。

## 3. 主键与时间

- 主键：`BIGINT UNSIGNED AUTO_INCREMENT`，API 序列化为字符串；
- 时间：`DATETIME(3)`，统一按 `Asia/Shanghai` 存储，不使用 `TIMESTAMP`；
- 不在用户表里存时区字段；
- API 返回北京时间或带 `+08:00` 的 ISO-8601；
- JDBC 连接保持 `serverTimezone=Asia/Shanghai`；
- 所有表必须有 `created_at`、`updated_at`：

```sql
created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
  ON UPDATE CURRENT_TIMESTAMP(3)
```

注意：登录更新 `last_login_at` 时，`updated_at` 也会自动更新。

## 4. 角色与状态

访问级别与账号角色分开：

- 未登录：没有 `currentUser`，只能访问公开接口；
- 已登录：有 `currentUser`，按 `role` 判断权限。

`auth_user.role` 只存账号角色，游客不落库：

```text
1 = USER（普通用户）
2 = ADMIN（管理员）
3 = SUPER_ADMIN（超级管理员）
```

`auth_user.status`：

```text
0 = DISABLED（禁用）
1 = ACTIVE（正常）
```

## 5. V1：`auth_user`

| 字段 | 类型 | 约束/默认值 | 说明 |
|---|---|---|---|
| `id` | BIGINT UNSIGNED | PK, AUTO_INCREMENT | 主键 |
| `username` | VARCHAR(50) | NOT NULL | 用户名，唯一，大小写不敏感 |
| `password_hash` | VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin | NOT NULL | BCrypt / Argon2 |
| `nickname` | VARCHAR(50) | NOT NULL | 昵称；未填时由 Service 写入 username |
| `avatar_url` | VARCHAR(1024) | NULL | 头像 URL |
| `bio` | VARCHAR(255) | NULL | 个人简介 |
| `role` | TINYINT UNSIGNED | NOT NULL DEFAULT 1 | 1/2/3 |
| `status` | TINYINT UNSIGNED | NOT NULL DEFAULT 1 | 0/1 |
| `token_version` | INT UNSIGNED | NOT NULL DEFAULT 0 | 令牌版本号（V3 新增），+1 后旧 Access Token 全部失效 |
| `last_login_at` | DATETIME(3) | NULL | 最近成功登录时间 |
| `created_at` | DATETIME(3) | NOT NULL DEFAULT CURRENT_TIMESTAMP(3) | 创建时间 |
| `updated_at` | DATETIME(3) | NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) | 更新时间 |

约束与索引：

```text
uk_auth_user_username (username)
idx_auth_user_role_status (role, status)
idx_auth_user_created_at (created_at)

ck_auth_user_role CHECK (role IN (1, 2, 3))
ck_auth_user_status CHECK (status IN (0, 1))
```

V1 不包含：

- `email` / `phone`：等邮箱、短信能力具备后新增迁移；
- `auth_verification_code`：等找回密码流程实现后新增；
- `auth_session` / `auth_refresh_token`：等登录会话方案确定后新增。

## 6. 认证会话：JWT + Refresh Token

- Access Token：JWT HS256，默认 15 分钟，携带 `sub`（用户 ID）、`username`、`tv`（令牌版本号）和 `client`（客户端类型 web/android/ios，V4）；
- `tv` 与 `auth_user.token_version` 比对，不一致则令牌失效（V3）；
- Refresh Token：32 字节随机串，只把 SHA-256 哈希写入数据库，默认 7 天；通过 HttpOnly Cookie（`Path=/api/auth`、`SameSite=Strict`）下发；
- 刷新时轮换：旧 Refresh Token 立即撤销，签发新的一对 Token；
- 重放检测：按撤销原因区分处理——安全吊销或超宽限期（10 秒）的轮换重放视为盗用信号，吊销该用户全部 Refresh Token 并将 `token_version` +1，强制重新登录；宽限期内的轮换重放视为并发冲突、登出后的重放仅提示，均不株连；
- 退出登录撤销当前 Refresh Token 并清除 Cookie；
- 修改密码撤销该用户全部 Refresh Token 并将 `token_version` +1，旧 Access Token 立即失效；
- 用户角色每次请求从数据库读取，角色变更立即生效。

### `auth_refresh_token`（V2）

| 字段 | 类型 | 约束/默认值 | 说明 |
|---|---|---|---|
| `id` | BIGINT UNSIGNED | PK, AUTO_INCREMENT | 主键 |
| `user_id` | BIGINT UNSIGNED | NOT NULL | FK → `auth_user.id`，ON DELETE CASCADE |
| `client` | VARCHAR(16) | NOT NULL DEFAULT 'web' | 客户端类型 web/android/ios（V4 新增），登录时声明，轮换换发时沿用 |
| `token_hash` | CHAR(64) | NOT NULL | Refresh Token 的 SHA-256 哈希 |
| `expires_at` | DATETIME(3) | NOT NULL | 过期时间 |
| `revoked_at` | DATETIME(3) | NULL | 撤销时间 |
| `revoked_reason` | VARCHAR(16) | NULL | 撤销原因（V5 新增）：rotated-轮换, logout-登出, security-安全事件 |
| `created_at` | DATETIME(3) | NOT NULL DEFAULT CURRENT_TIMESTAMP(3) | 创建时间 |
| `updated_at` | DATETIME(3) | NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) | 更新时间 |

约束与索引：

```text
uk_auth_refresh_token_hash (token_hash)
idx_auth_refresh_token_user (user_id)
idx_auth_refresh_token_expires (expires_at)
fk_auth_refresh_token_user
```

## 7. 业务表

AI 对话三表已在 V6–V8 落地；其余业务域按演进逐步追加迁移，不在 V1 提前建表。

### `ai_chat_session`（V6）

| 字段 | 类型 | 约束/默认值 | 说明 |
|---|---|---|---|
| `id` | BIGINT UNSIGNED | PK, AUTO_INCREMENT | 主键 |
| `user_id` | BIGINT UNSIGNED | NOT NULL，FK → `auth_user.id`，ON DELETE CASCADE | 归属用户 |
| `title` | VARCHAR(64) | NOT NULL | 会话标题（默认取首条消息开头，可重命名） |
| `created_at` | DATETIME(3) | NOT NULL DEFAULT CURRENT_TIMESTAMP(3) | 创建时间 |
| `updated_at` | DATETIME(3) | NOT NULL DEFAULT ... ON UPDATE ... | 最近活跃时间，会话列表按它倒序；重命名显式保持原值不打乱排序 |

索引：`idx_ai_chat_session_user (user_id)`

### `ai_chat_message`（V6）

| 字段 | 类型 | 约束/默认值 | 说明 |
|---|---|---|---|
| `id` | BIGINT UNSIGNED | PK, AUTO_INCREMENT | 主键 |
| `session_id` | BIGINT UNSIGNED | NOT NULL，FK → `ai_chat_session.id`，ON DELETE CASCADE | 所属会话 |
| `role` | VARCHAR(16) | NOT NULL | 消息角色：user / assistant |
| `content` | TEXT | NOT NULL | 消息内容 |
| `created_at` | DATETIME(3) | NOT NULL DEFAULT CURRENT_TIMESTAMP(3) | 创建时间 |

索引：`idx_ai_chat_message_session (session_id)`

### `ai_chat_usage`（V7，V8 调整）

| 字段 | 类型 | 约束/默认值 | 说明 |
|---|---|---|---|
| `id` | BIGINT UNSIGNED | PK, AUTO_INCREMENT | 主键 |
| `user_id` | BIGINT UNSIGNED | NOT NULL，FK → `auth_user.id`，ON DELETE CASCADE | 用户ID |
| `session_id` | BIGINT UNSIGNED | NULL（V8 起），FK → `ai_chat_session.id`，ON DELETE CASCADE | 会话ID；新会话调用失败时为空 |
| `prompt_tokens` | INT UNSIGNED | NOT NULL DEFAULT 0 | 输入 token 数（含历史上下文） |
| `completion_tokens` | INT UNSIGNED | NOT NULL DEFAULT 0 | 输出 token 数 |
| `created_at` | DATETIME(3) | NOT NULL DEFAULT CURRENT_TIMESTAMP(3) | 创建时间 |

索引：`idx_ai_chat_usage_user_created (user_id, created_at)`

配额统计语义：成功与失败调用各落一行（失败为 0 token），`COUNT(*)` 支撑每日次数配额、`SUM(prompt_tokens + completion_tokens)` 支撑每日 token 配额。

### 后续业务表演进

```text
campus_location
campus_location_image
campus_tag
campus_announcement

memory
memory_image
memory_tag
memory_draft
memory_draft_image
memory_draft_tag
memory_comment
memory_like
memory_favorite
memory_comment_like
```

## 8. 迁移规则

- 文件：`V{序号}__{描述}.sql`，放在 `src/main/resources/db/migration/`；
- 已执行的迁移不得修改，只能追加新版本；
- 一个迁移只做一件逻辑变更；
- 迁移与对应代码放在同一次提交；
- V1 建 `auth_user`，V2 建 `auth_refresh_token`；
- 不写种子数据；默认超级管理员由 `local` profile 的 Seeder 创建；
- 生产环境不允许绕过 Flyway 手工改表。

## 9. 变更管控

### DDL

- 只能通过新增 Flyway 迁移完成；
- 禁止使用 Navicat、mysql 客户端或任何运维工具手工执行 `ALTER/DROP/CREATE`；
- 已跟踪的迁移文件不可修改，PR 审查时重点检查版本号与文件差异。

### DML

- 本地开发可以直接修改测试数据；
- 执行前先说明目标库、SQL、影响行数，并用 `SELECT` 确认范围；
- 生产数据变更必须通过后台接口，或经过确认、备份后的 SQL 脚本；
- 禁止在 `flyway_schema_history` 上做任何数据修改。

### 数据库账号

| 账号 | 权限 | 用途 |
|---|---|---|
| `campus_migrator` | 业务库 DDL + DML | 发布时执行 Flyway |
| `campus_app` | 业务表 DML，无 DDL | 应用运行 |
| `campus_reader` | 业务表 SELECT | Navicat 日常查看、排查问题 |

生产环境不要使用 `root`；`campus_app` 不授予 DDL，也不授予 `flyway_schema_history` 的权限。应用 datasource 使用 `campus_app`，Flyway 通过 `spring.flyway.user/password` 使用 `campus_migrator`。

新增业务表后，需要为 `campus_app` 补充该表的 `SELECT/INSERT/UPDATE/DELETE` 授权；只读排查使用 `campus_reader`。

### AI 执行约束

- AI 只允许访问本地/测试数据库，不持有生产写账号；
- AI 禁止交互式 mysql，只允许 `mysql -e "SELECT ..."` 形式的只读查询；
- AI 禁止通过 Bash 执行 DDL/DML、Flyway CLI 迁移和强制推送；
- 已跟踪的 Flyway 迁移文件禁止被 AI 修改；
- 上述限制由 `.claude/settings.json` 的权限规则和 `.claude/hooks` 脚本共同执行。
