package com.foxl0323.smartcampus.runner;

import com.foxl0323.smartcampus.entity.AuthUser;
import com.foxl0323.smartcampus.enums.UserRoleEnum;
import com.foxl0323.smartcampus.enums.UserStatusEnum;
import com.foxl0323.smartcampus.mapper.AuthUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
@Profile("local")
@RequiredArgsConstructor
public class DefaultAdminSeeder implements ApplicationRunner {

    private final AuthUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.security.default-admin.username:admin}")
    private String username;

    @Value("${app.security.default-admin.password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(password)) {
            log.warn("未配置 app.security.default-admin.password，跳过默认超级管理员初始化");
            return;
        }
        if (userMapper.findByUsername(username) != null) {
            return;
        }

        AuthUser user = new AuthUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setNickname("超级管理员");
        user.setRole(UserRoleEnum.SUPER_ADMIN.getCode());
        user.setStatus(UserStatusEnum.ACTIVE.getCode());
        userMapper.insert(user);
        log.info("默认超级管理员已创建：{}，请登录后尽快修改密码", username);
    }
}
