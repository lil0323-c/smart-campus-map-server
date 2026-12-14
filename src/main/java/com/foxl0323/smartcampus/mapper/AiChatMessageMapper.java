package com.foxl0323.smartcampus.mapper;

import com.foxl0323.smartcampus.entity.AiChatMessage;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AiChatMessageMapper {

    int insert(AiChatMessage message);

    /** 会话全部消息，按时间正序（会话详情页用） */
    List<AiChatMessage> findBySessionId(@Param("sessionId") Long sessionId);

    /** 最近 N 条消息，按时间倒序返回（拼模型上下文用，调用方再反转） */
    List<AiChatMessage> findRecentBySessionId(@Param("sessionId") Long sessionId, @Param("limit") int limit);
}
