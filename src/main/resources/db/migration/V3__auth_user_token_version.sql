-- V3: 访问令牌版本号
-- token_version +1 后，所有携带旧版本号的 Access Token 立即失效；
-- 用于修改密码、检测到 Refresh Token 重放（疑似被盗）后的全员强制下线

ALTER TABLE auth_user
  ADD COLUMN token_version INT UNSIGNED NOT NULL DEFAULT 0
  COMMENT '令牌版本号，+1 后旧 Access Token 全部失效'
  AFTER status;
