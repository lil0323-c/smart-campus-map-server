package com.foxl0323.smartcampus.service;

import com.foxl0323.smartcampus.dto.auth.ChangePasswordRequest;
import com.foxl0323.smartcampus.dto.auth.LoginRequest;
import com.foxl0323.smartcampus.dto.auth.RegisterRequest;
import com.foxl0323.smartcampus.dto.auth.AuthUserResponse;

public interface AuthService {

    void register(RegisterRequest request);

    AuthTokens login(LoginRequest request);

    AuthTokens refresh(String rawRefreshToken);

    void logout(String rawRefreshToken);

    AuthUserResponse me();

    void changePassword(ChangePasswordRequest request);
}
