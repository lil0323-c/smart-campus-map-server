-- V6: AI 对话会话与消息表

CREATE TABLE ai_chat_session (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
  title VARCHAR(64) NOT NULL COMMENT '会话标题（取首条消息开头）',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_ai_chat_session_user (user_id),
  CONSTRAINT fk_ai_chat_session_user
    FOREIGN KEY (user_id) REFERENCES auth_user(id)
    ON DELETE CASCADE
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='AI 对话会话表';

CREATE TABLE ai_chat_message (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  session_id BIGINT UNSIGNED NOT NULL COMMENT '会话ID',
  role VARCHAR(16) NOT NULL COMMENT '消息角色：user / assistant',
  content TEXT NOT NULL COMMENT '消息内容',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_ai_chat_message_session (session_id),
  CONSTRAINT fk_ai_chat_message_session
    FOREIGN KEY (session_id) REFERENCES ai_chat_session(id)
    ON DELETE CASCADE
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='AI 对话消息表';
