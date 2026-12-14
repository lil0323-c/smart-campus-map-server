-- V7: AI 对话 token 用量表（限流与成本审计）

CREATE TABLE ai_chat_usage (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
  session_id BIGINT UNSIGNED NOT NULL COMMENT '会话ID',
  prompt_tokens INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '输入 token 数（含历史上下文）',
  completion_tokens INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '输出 token 数',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_ai_chat_usage_user_created (user_id, created_at),
  CONSTRAINT fk_ai_chat_usage_user
    FOREIGN KEY (user_id) REFERENCES auth_user(id)
    ON DELETE CASCADE,
  CONSTRAINT fk_ai_chat_usage_session
    FOREIGN KEY (session_id) REFERENCES ai_chat_session(id)
    ON DELETE CASCADE
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='AI 对话 token 用量表';
