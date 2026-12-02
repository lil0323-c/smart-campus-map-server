package com.foxl0323.smartcampus.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum UserRoleEnum {

    USER(1, "普通用户"),
    ADMIN(2, "管理员"),
    SUPER_ADMIN(3, "超级管理员");

    private final Integer code;
    private final String desc;
}
