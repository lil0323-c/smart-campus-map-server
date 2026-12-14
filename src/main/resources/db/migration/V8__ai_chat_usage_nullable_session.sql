-- V8: ai_chat_usage.session_id 允许 NULL
-- 失败调用（含新会话失败）也落一条 0 token 的用量记录参与每日次数配额；
-- 新会话失败时不存在会话，故该列需要允许为空。成功调用的存量与新数据不受影响。

ALTER TABLE ai_chat_usage
  MODIFY session_id BIGINT UNSIGNED NULL COMMENT '会话ID（新会话调用失败时为空）';
