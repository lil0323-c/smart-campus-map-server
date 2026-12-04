-- V5: refresh token 撤销原因
-- 区分 rotated（正常轮换）/ logout（主动登出）/ security（安全事件吊销），
-- 避免并发刷新、logout 后旧 Cookie 重放被误判为盗用而全端强制下线

ALTER TABLE auth_refresh_token
  ADD COLUMN revoked_reason VARCHAR(16) DEFAULT NULL
  COMMENT '撤销原因：rotated-正常轮换, logout-主动登出, security-安全事件'
  AFTER revoked_at;
