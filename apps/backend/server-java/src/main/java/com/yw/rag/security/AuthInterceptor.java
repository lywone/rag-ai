/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.security;

import com.yw.rag.common.AppException;
import com.yw.rag.user.UserEntity;
import com.yw.rag.user.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    public static final String CURRENT_USER_ATTRIBUTE = "yw.currentUser";

    private final JwtService jwtService;
    private final UserRepository userRepository;

    @Override
    public boolean preHandle(
            @NonNull HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull Object handler) {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new AppException.Unauthorized("登录状态已失效");
        }
        String token = authorization.substring(7).trim();
        if (token.isEmpty()) {
            throw new AppException.Unauthorized("登录状态已失效");
        }
        long userId = jwtService.parseUserId(token);
        UserEntity user = userRepository
                .findById(userId)
                .orElseThrow(() -> new AppException.Unauthorized("登录状态已失效"));
        request.setAttribute(CURRENT_USER_ATTRIBUTE, new AuthenticatedUser(user.getId(), user.getUsername()));
        return true;
    }
}
