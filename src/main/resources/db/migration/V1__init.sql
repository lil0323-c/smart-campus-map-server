-- V1: 认证基础表
-- 时间统一按 Asia/Shanghai 存储，使用 DATETIME(3)

CREATE TABLE auth_user (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  username VARCHAR(50) NOT NULL COMMENT '用户名（大小写不敏感）',
  password_hash VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '密码哈希（BCrypt/Argon2）',
  nickname VARCHAR(50) NOT NULL COMMENT '昵称',
  avatar_url VARCHAR(1024) DEFAULT NULL COMMENT '头像 URL',
  bio VARCHAR(255) DEFAULT NULL COMMENT '个人简介',
  role TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '角色：1-普通用户, 2-管理员, 3-超级管理员；游客不落库',
  status TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '状态：0-禁用, 1-正常',
  last_login_at DATETIME(3) DEFAULT NULL COMMENT '最近成功登录时间',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_auth_user_username (username),
  KEY idx_auth_user_role_status (role, status),
  KEY idx_auth_user_created_at (created_at),
  CONSTRAINT ck_auth_user_role CHECK (role IN (1, 2, 3)),
  CONSTRAINT ck_auth_user_status CHECK (status IN (0, 1))
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='用户账号表';
