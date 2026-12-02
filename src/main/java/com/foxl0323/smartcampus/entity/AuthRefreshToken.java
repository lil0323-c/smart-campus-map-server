package com.foxl0323.smartcampus.entity;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AuthRefreshToken {

    private Long id;
    private Long userId;
    private String client;
    private String tokenHash;
    private LocalDateTime expiresAt;
    private LocalDateTime revokedAt;
    private String revokedReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
