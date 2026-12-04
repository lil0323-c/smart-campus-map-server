-- V4: refresh token 会话记录客户端类型
-- 登录时声明，refresh 轮换换发新 Access Token 时沿用，保证 client claim 不丢失

ALTER TABLE auth_refresh_token
  ADD COLUMN client VARCHAR(16) NOT NULL DEFAULT 'web'
  COMMENT '客户端类型：web/android/ios，登录时声明'
  AFTER user_id;
