package com.foxl0323.smartcampus.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum UserStatusEnum {

    DISABLED(0, "禁用"),
    ACTIVE(1, "正常");

    private final Integer code;
    private final String desc;
}
