# 使用 Apifox 同步接口文档

项目通过 springdoc 输出 OpenAPI JSON，Apifox 负责展示、调试和协作。本文只描述 Apifox 的接入流程。

## 1. 启动本地服务

确保本地 `application-local.yml` 中开启：

```yaml
springdoc:
  api-docs:
    enabled: true
```

启动：

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

验证 OpenAPI：

```bash
curl -s http://localhost:8080/v3/api-docs | head
```

正常应返回以 `{"openapi": ...}` 开头的 JSON。

## 2. 导入到 Apifox

1. 打开 Apifox 项目；
2. 进入「导入数据」；
3. 选择 **OpenAPI / Swagger**；
4. 导入方式选择 **URL**；
5. 填写：

```text
http://localhost:8080/v3/api-docs
```

6. 导入模式选择 **智能合并**，不要直接覆盖；
7. 确认导入。

导入后应看到按 `@Tag` 分组的接口，例如：

- 系统：`/api/system/ping`
- 认证：注册、登录、刷新、退出、当前用户、修改密码

> Springdoc 的 OpenAPI 是实时生成的，修改 Controller 与请求/响应模型后重启服务，再重新导入即可。

## 3. 配置环境

在 Apifox 中新建环境，例如 `local`：

| 变量 | 值 |
|---|---|
| `baseUrl` | `http://localhost:8080` |
| `accessToken` | 登录接口返回的 accessToken |

请求地址建议写成：

```text
{{baseUrl}}/api/auth/login
```

## 4. 配置登录 Token

### 推荐做法：目录级后置脚本（重导入不丢失）

接口级的后置脚本会在每次导入（包括智能合并）时被重置。正确姿势是把脚本放在**「认证」目录**上，接口通过继承生效——导入只重建接口节点，不动目录配置：

1. 选中「认证」目录 → 后置操作 → 自定义脚本：

```javascript
// 登录成功后自动把 accessToken 写入环境变量；
// 其他接口响应无此字段时自动跳过，不影响目录内其他接口
const resp = pm.response.json();
if (resp && resp.data && resp.data.accessToken) {
    pm.environment.set("accessToken", resp.data.accessToken);
}
```

2. Bearer 认证配置在**项目级或目录级**：认证方式选 Bearer Token，值填 `{{accessToken}}`；子接口选「继承父级」。

之后每次调登录接口，`accessToken` 自动写入环境变量，无需手动复制。refresh 依赖 Cookie（见下），Apifox 客户端自动携带，不需要脚本。

### 手动方式（不配置脚本时）

1. 调用登录接口：

```http
POST /api/auth/login
Content-Type: application/json
```

```json
{
  "username": "admin",
  "password": "你的本地管理员密码"
}
```

2. 从响应中取：

```text
data.accessToken
```

3. 在环境变量中填入 `accessToken`，或给需要登录的请求手动添加 Header：

```http
Authorization: Bearer {{accessToken}}
```

需要登录的接口：

- `POST /api/auth/logout`
- `GET /api/auth/me`
- `POST /api/auth/change-password`
- AI 对话全部接口（`POST /api/ai/chat/stream`、`GET /api/ai/sessions`、`GET /api/ai/sessions/{id}/messages`、`PATCH /api/ai/sessions/{id}`、`DELETE /api/ai/sessions/{id}`）

> SSE 流式接口（`/api/ai/chat/stream`）在 Apifox 中按 `text/event-stream` 响应调试即可看到逐块推送的事件序列（delta → done/error）；网页前端则需用 fetch + ReadableStream 解析（EventSource 不支持自定义请求头）。

公开接口：

- `POST /api/auth/register`（注册不自动登录，需再调登录）
- `POST /api/auth/login`
- `POST /api/auth/refresh`（依赖 Cookie，见下）
- `GET /api/system/ping`

Access Token 默认 15 分钟过期；过期后调 `/api/auth/refresh` 换新，或重新登录。

### Refresh Token 与 Cookie

- 登录成功后，服务端通过 `Set-Cookie` 下发 Refresh Token（HttpOnly、`Path=/api/auth`、`SameSite=Strict`），响应体中**没有** refreshToken 字段；
- Apifox 客户端会自动保存并携带 Cookie：调 `/api/auth/refresh`、`/api/auth/logout` 时无需任何请求体，直接发送即可；
- 每次 refresh 会轮换：旧 Token 立即失效，新 Token 重新写入 Cookie；
- 若 refresh 返回 401「缺少刷新令牌」，说明 Cookie 未保存（例如登录响应被忽略），重新登录即可。

## 5. 定时同步

接口稳定后，可以在 Apifox 里把本次 URL 导入保存为「定时导入」：

- 模式：智能合并；
- 频率：按项目节奏，例如每天一次；
- 这样不会覆盖 Apifox 中手写的说明、Mock 和测试用例。

## 6. OpenAPI 版本兼容

springdoc 3.x 默认输出 OpenAPI 3.1。如果 Apifox 导入时字段缺失，可在本地配置中改为 3.0：

```yaml
springdoc:
  api-docs:
    version: openapi-3-0
```

重启服务后重新导入。

## 7. 常见问题

### 访问 `/v3/api-docs` 返回 404

检查：

- 是否使用 `local` profile 启动；
- `springdoc.api-docs.enabled` 是否为 `true`；
- 端口是否被修改；
- 是否误用了生产配置（生产默认关闭文档）。

### 导入后接口重复

重新导入时选择「智能合并」，不要选择直接覆盖或重复创建。

### 重新导入后后置脚本被清空

后置脚本配置在接口节点上时，导入（包括智能合并）会重建接口节点并清掉脚本。解决办法：把脚本放到**目录级后置操作**（如「认证」目录提取 token 脚本），接口选「继承」，目录配置不受导入影响。详见第 4 节。

### 登录接口返回 401

- 确认用户名密码正确；
- 账号状态是否正常；
- 管理员账号是否已在 local profile 初始化。

### Apifox 请求报 CORS

Apifox 客户端请求不受浏览器 CORS 限制；如果通过浏览器代理或页面工具请求，需要检查后端 `app.cors.allowed-origins`。

## 8. 生产环境

生产环境保持：

```text
API_DOCS_ENABLED=false
```

不要让 `/v3/api-docs` 暴露在公网；如确需内网访问，由 Nginx 限制来源。

## 9. 文件位置

- 生成逻辑：Controller 与请求/响应模型上的 `@Tag`、`@Operation`、`@Schema`
- OpenAPI 元数据：`config/OpenApiConfig.java`
- 接口响应约定：`docs/api-conventions.md`
- 本文档只描述 Apifox 操作，不重复接口字段定义。
