# 部署注意清单

上线部署前逐项核对，全部打勾后再发布。配置项的含义见 `application.yml`，数据库要求见 `docs/database.md`。

## 1. 认证与安全

- [ ] `JWT_SECRET` 已设置为生产专用密钥（至少 32 字节），**不是** local 默认值 `change-me-local-jwt-secret-at-least-32-bytes`
- [ ] `REFRESH_COOKIE_SECURE` 未被覆盖为 false（全局默认 true，Cookie 仅 HTTPS 传输）；同时确认站点已启用 HTTPS
- [ ] `REFRESH_COOKIE_SAME_SITE` 按需确认：前后端同站保持 `Strict`；若跨站部署需改为 `Lax` 并另行评估 CSRF 防护
- [ ] `DEFAULT_ADMIN_PASSWORD` 已设置强密码（若初始化管理员）；首次登录后立即修改
- [ ] `JWT_ACCESS_TOKEN_TTL` / `JWT_REFRESH_TOKEN_TTL` 确认符合预期（默认 15 分钟 / 7 天）

## 2. 数据库

- [ ] `DB_URL` 指向生产库，URL 中去掉 `createDatabaseIfNotExist=true`（生产库应预先按规范建库）
- [ ] `DB_USERNAME` / `DB_PASSWORD` 为应用账号 `campus_app`（非 root，无 DDL 权限），见 `docs/database.md` 第 9 节
- [ ] `spring.flyway.user` / `spring.flyway.password` 为迁移账号 `campus_migrator`
- [ ] `FLYWAY_ENABLED=true`，首次部署前确认 Flyway 迁移可从基线执行；生产不允许绕过 Flyway 手工改表
- [ ] 数据库连接 `useSSL` 按生产 MySQL 配置调整（本地默认 false）

## 3. 网络与文档

- [ ] `API_DOCS_ENABLED=false` —— 生产不暴露 `/v3/api-docs`（见 `docs/apifox.md` 第 8 节）
- [ ] `SWAGGER_UI_ENABLED=false`
- [ ] `APP_CORS_ALLOWED_ORIGINS` 为显式域名列表（不能用 `*`）；若生产走 Nginx 同源反代 `/api`，CORS 实际不生效，配置仅作兜底
- [ ] HTTPS 终结与 `/api` 反代已在 Nginx（或网关）配置完成，且会透传 `Set-Cookie` / Cookie 头
- [ ] Actuator 仅暴露 `health,info`，且端口/路径不对公网开放

## 4. 运行环境

- [ ] `SERVER_PORT` 与反代配置一致
- [ ] 时区：JVM 与 MySQL 均按 `Asia/Shanghai`（与代码中的 `ZoneId` 一致）
- [ ] 日志级别为 `info` 及以上，不输出 debug；日志中不出现密码、Token、Cookie 值
- [ ] 进程以非 root 用户运行；配置文件中的密钥不进入镜像/仓库

## 5. 上线后冒烟验证

- [ ] `GET /api/system/ping` 返回统一响应
- [ ] 登录后响应含 `Set-Cookie`（HttpOnly + Secure + SameSite + `Path=/api/auth`），响应体无 refreshToken
- [ ] `/api/auth/refresh` 仅凭 Cookie 可换发新 Token，且旧 Refresh Token 立即失效（轮换生效）
- [ ] `/api/auth/logout` 后 Cookie 被清除、原 Refresh Token 不可用
- [ ] 错误响应符合 `docs/api-conventions.md` 第 4 节（无堆栈泄露）
