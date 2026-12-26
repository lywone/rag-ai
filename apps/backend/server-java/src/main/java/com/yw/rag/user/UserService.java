/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.user;

import com.yw.rag.common.AppException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserRead register(AuthCredentials credentials) {
        if (userRepository.existsByUsername(credentials.username())) {
            throw new AppException.Conflict("用户名已存在");
        }
        UserEntity user = new UserEntity();
        user.setUsername(credentials.username());
        user.setPasswordHash(passwordEncoder.encode(credentials.password()));
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new AppException.Conflict("用户名已存在");
        }
        return UserRead.of(user);
    }

    public UserRead findPublicById(long userId) {
        return userRepository
                .findById(userId)
                .map(UserRead::of)
                .orElseThrow(() -> new AppException.Unauthorized("登录状态已失效"));
    }
}
