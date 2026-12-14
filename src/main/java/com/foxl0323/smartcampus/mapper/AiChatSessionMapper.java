package com.foxl0323.smartcampus.mapper;

import com.foxl0323.smartcampus.entity.AiChatSession;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AiChatSessionMapper {

    int insert(AiChatSession session);

    AiChatSession findById(@Param("id") Long id);

    /** 当前用户的会话列表，按最近活跃倒序 */
    List<AiChatSession> findByUserId(@Param("userId") Long userId);

    /** 刷新会话活跃时间（有新消息时调用） */
    int touch(@Param("id") Long id);

    /** 更新会话标题（重命名；不改变最近活跃排序） */
    int updateTitle(@Param("id") Long id, @Param("title") String title);

    /** 按ID物理删除会话（消息与用量由外键 ON DELETE CASCADE 连带删除） */
    int deleteById(@Param("id") Long id);
}
