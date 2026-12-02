package com.foxl0323.smartcampus.service;

import com.foxl0323.smartcampus.dto.auth.ChangePasswordDTO;
import com.foxl0323.smartcampus.dto.auth.LoginDTO;
import com.foxl0323.smartcampus.dto.auth.RegisterDTO;
import com.foxl0323.smartcampus.vo.auth.AuthUserVO;

public interface AuthService {

    void register(RegisterDTO request);

    AuthTokens login(LoginDTO request);

    AuthTokens refresh(String rawRefreshToken);

    void logout(String rawRefreshToken);

    AuthUserVO me();

    void changePassword(ChangePasswordDTO request);
}
