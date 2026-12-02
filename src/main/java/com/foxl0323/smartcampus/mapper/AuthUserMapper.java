package com.foxl0323.smartcampus.mapper;

import com.foxl0323.smartcampus.entity.AuthUser;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AuthUserMapper {

    AuthUser findById(@Param("id") Long id);

    AuthUser findByUsername(@Param("username") String username);

    int insert(AuthUser user);

    int updatePassword(@Param("id") Long id, @Param("passwordHash") String passwordHash);

    int updateLastLoginAt(@Param("id") Long id, @Param("lastLoginAt") LocalDateTime lastLoginAt);

    int incrementTokenVersion(@Param("id") Long id);
}
