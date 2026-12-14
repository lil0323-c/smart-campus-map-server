package com.foxl0323.smartcampus.mapper;

import com.foxl0323.smartcampus.entity.AiChatUsage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AiChatUsageMapper {

    int insert(AiChatUsage usage);

    /** 用户今日调用次数（含 0 token 的失败调用记录，每日次数配额校验用） */
    int countTodayByUserId(@Param("userId") Long userId);

    /** 用户今日 token 总消耗（每日配额校验用） */
    long sumTodayTokensByUserId(@Param("userId") Long userId);
}
