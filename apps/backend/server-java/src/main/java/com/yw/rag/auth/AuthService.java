/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.auth;

import com.yw.rag.common.AppException;
import com.yw.rag.security.JwtService;
import com.yw.rag.user.LoginCredentials;
import com.yw.rag.user.LoginData;
import com.yw.rag.user.UserEntity;
import com.yw.rag.user.UserRead;
import com.yw.rag.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public LoginData login(LoginCredentials credentials) {
        UserEntity user = userRepository
                .findByUsername(credentials.username())
                .orElseThrow(() -> new AppException.Unauthorized("用户名或密码错误"));
        if (!passwordEncoder.matches(credentials.password(), user.getPasswordHash())) {
            throw new AppException.Unauthorized("用户名或密码错误");
        }
        return new LoginData(jwtService.createAccessToken(user.getId(), user.getUsername()), UserRead.of(user));
    }
}
