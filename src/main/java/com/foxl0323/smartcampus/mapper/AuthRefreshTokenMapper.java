package com.foxl0323.smartcampus.mapper;

import com.foxl0323.smartcampus.entity.AuthRefreshToken;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AuthRefreshTokenMapper {

    int insert(AuthRefreshToken token);

    AuthRefreshToken findByHash(@Param("tokenHash") String tokenHash);

    int revokeById(@Param("id") Long id, @Param("revokedAt") LocalDateTime revokedAt,
                   @Param("reason") String reason);

    int revokeAllByUserId(@Param("userId") Long userId, @Param("revokedAt") LocalDateTime revokedAt,
                          @Param("reason") String reason);
}
