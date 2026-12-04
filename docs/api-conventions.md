# 接口约定

## 1. 统一响应

所有接口返回 `ApiResponse`：

```json
{
  "code": 200,
  "message": "操作成功",
  "data": {}
}
```

- `code` 与 HTTP 状态码一致；
- 成功时 HTTP 状态为 200，`code` 为 200；
- 失败时 HTTP 状态与 `code` 一致，`data` 为 `null`；
- 业务错误文案使用中文，不返回堆栈或内部细节。

## 2. 分页

分页接口返回 `PageResult`：

```json
{
  "items": [],
  "total": 100,
  "page": 1,
  "size": 20
}
```

- `page` 从 1 开始；
- `size` 为每页条数；
- `items` 不允许为 `null`，无数据时返回空数组。

## 3. ID 与时间

- BIGINT / Long 类型 ID 序列化为字符串，避免前端 JS 精度丢失；
- 原始 `long` 类型的统计值（如 `total`）仍为数字；
- 时间使用 `DATETIME(3)`，统一按 `Asia/Shanghai` 存储；
- API 时间字段使用带时区的 ISO-8601，例如：

```text
2026-11-30T15:37:06.885+08:00
```

## 4. 错误处理

统一由 `GlobalExceptionHandler` 转换，常见映射：

| 场景 | HTTP 状态 | message |
|---|---|---|
| 参数校验失败 | 400 | 具体字段错误 |
| 缺少参数 | 400 | 缺少必填参数：xxx |
| 参数类型错误 | 400 | 参数类型错误：xxx |
| 请求体格式错误 | 400 | 请求体格式错误 |
| 未登录 | 401 | 未登录或登录已过期 |
| 无权限 | 403 | 无权限 |
| 接口不存在 | 404 | 接口不存在 |
| 请求方法不支持 | 405 | 请求方法不支持：xxx |
| 请求内容类型不支持 | 415 | 请求内容类型不支持：xxx |
| 服务器内部错误 | 500 | 服务器内部错误 |

500 只记录服务端日志，不向前端返回异常堆栈。

**信封错误（例外规则）**：登录、修改密码接口「本身的业务失败」（如密码错误、账号被禁用）返回 **HTTP 200 + `code≠200` + `message`**，不使用 HTTP 401/403。原因：HTTP 401 保留给「登录态失效」（缺 token、token 过期/无效、refresh 失败），前端拦截器只对真 401 做续期处理，业务失败由 `code` 判断。此类错误抛出 `EnvelopeBusinessException`。

## 5. 认证

- 访问受保护接口时携带请求头：

```http
Authorization: Bearer <accessToken>
```

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| POST | `/api/auth/register` | 公开 | 注册（不自动登录），成功后再调登录 |
| POST | `/api/auth/login` | 公开 | 用户名密码登录，下发 Refresh Token Cookie；可声明 `client: web/android/ios`（默认 web） |
| POST | `/api/auth/refresh` | 公开 | 用 Cookie 中的 Refresh Token 换取新 Token，无请求体 |
| POST | `/api/auth/logout` | 登录 | 撤销 Cookie 中的 Refresh Token 并清除该 Cookie |
| GET | `/api/auth/me` | 登录 | 当前用户信息 |
| POST | `/api/auth/change-password` | 登录 | 修改密码并撤销全部 Refresh Token |

- Access Token 默认 15 分钟，Refresh Token 默认 7 天；
- `exp` 校验的时钟容忍（clock skew）收紧为 5 秒（Spring 默认 60 秒，短 TTL 下会明显「续命」）；
- Access Token 通过 JSON 响应体返回（`data.accessToken`），客户端自行保存；
- Refresh Token 只通过 `Set-Cookie` 下发，**不出现在任何响应体中**：
  - `HttpOnly`：JS 无法读取，防 XSS 窃取；
  - `Path=/api/auth`：仅 refresh / logout 接口会携带，业务请求不发送；
  - `SameSite=Strict`：跨站请求不携带，缓解 CSRF；
  - `Secure`：默认 true（仅 HTTPS 传输），本地 http 开发在 `application-local.yml` 覆盖为 false；
  - `Max-Age` 与 Refresh Token 有效期一致（7 天）；
- Refresh Token 轮换使用，每次 refresh 后旧 Token 立即失效、新 Token 写回 Cookie；
- **重放检测**：区分撤销原因（`rotated` 轮换 / `logout` 登出 / `security` 安全事件）。安全吊销或超宽限期的轮换重放视为盗用，吊销该用户全部令牌并强制重新登录；轮换后 10 秒宽限期内的重放视为并发冲突（返回 401「登录状态刷新中，请稍后重试」），登出后的重放仅提示重新登录，均不株连其他会话；
- **令牌版本号**：Access Token 携带 `tv` 版本号；修改密码或检测到重放后版本号 +1，旧 Access Token 立即失效，无需等 15 分钟自然过期；
- **客户端类型**：Access Token 携带 `client` claim（web/android/ios），登录时声明、refresh 换发时沿用会话记录；仅用于统计/日志，不作为安全决策依据；
- 浏览器/Apifox 客户端会自动携带 Cookie，客户端代码不需要也无法读取 Refresh Token；
- 未登录或 Token 无效返回 401，权限不足返回 403。

## 6. CORS

- 仅用于本地前后端分离开发；
- 允许来源通过 `app.cors.allowed-origins` 配置（必须是显式域名列表，不能为 `*`）；
- 生产环境使用 Nginx 同源反代 `/api`，不依赖 CORS；
- Refresh Token 使用 HttpOnly Cookie 携带，因此 `allowCredentials=true`，前端跨域请求需带 credentials。

## 7. OpenAPI

- JSON：`/v3/api-docs`；
- 本文档不打包 Swagger UI；
- Apifox 通过上述地址导入；
- Controller 使用 `@Tag` / `@Operation`，DTO/VO 字段使用 `@Schema`。

## 8. 系统检查接口

```http
GET /api/system/ping
```

返回统一响应结构，用于验证服务连通性、响应格式和时间序列化。
