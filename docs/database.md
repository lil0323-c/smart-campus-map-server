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
| `chat_` | AI 对话 | `chat_message` |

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

## 6. 登录方案确定后的 auth 表

| 方案 | 新增表 | 说明 |
|---|---|---|
| 数据库会话 Token | `auth_session` | Token 哈希、过期时间、撤销时间、最近使用时间 |
| JWT + Refresh Token | `auth_refresh_token` | Refresh Token 哈希、过期时间、撤销时间 |
| 纯 JWT | 不建表 | 无法主动注销/撤销，不推荐 |

## 7. 后续业务表演进

按业务域逐步追加迁移，不在 V1 提前建表：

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

chat_message
```

## 8. 迁移规则

- 文件：`V{序号}__{描述}.sql`，放在 `src/main/resources/db/migration/`；
- 已执行的迁移不得修改，只能追加新版本；
- 一个迁移只做一件逻辑变更；
- 迁移与对应代码放在同一次提交；
- V1 只建认证基础表，不写种子数据；
- 生产环境不允许绕过 Flyway 手工改表。
