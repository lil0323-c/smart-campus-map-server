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

## 5. CORS

- 仅用于本地前后端分离开发；
- 允许来源通过 `app.cors.allowed-origins` 配置；
- 生产环境使用 Nginx 同源反代 `/api`，不依赖 CORS；
- 使用 Bearer Token，不使用 Cookie，因此 `allowCredentials=false`。

## 6. OpenAPI

- JSON：`/v3/api-docs`；
- 本文档不打包 Swagger UI；
- Apifox 通过上述地址导入；
- Controller 使用 `@Tag` / `@Operation`，DTO/VO 字段使用 `@Schema`。

## 7. 系统检查接口

```http
GET /api/system/ping
```

返回统一响应结构，用于验证服务连通性、响应格式和时间序列化。
