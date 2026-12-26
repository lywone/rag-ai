/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.auth;

import com.yw.rag.common.ApiSuccess;
import com.yw.rag.security.AuthenticatedUser;
import com.yw.rag.security.CurrentUser;
import com.yw.rag.user.LoginCredentials;
import com.yw.rag.user.LoginData;
import com.yw.rag.user.UserRead;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/auth/login")
    public ApiSuccess<LoginData> login(@Valid @RequestBody LoginCredentials body) {
        return ApiSuccess.of(authService.login(body));
    }

    @PostMapping("/auth/logout")
    public Map<String, Boolean> logout(@CurrentUser AuthenticatedUser user) {
        return Map.of("success", true);
    }

    @GetMapping("/currentUser")
    public ApiSuccess<UserRead> currentUser(@CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(new UserRead(user.id(), user.username()));
    }
}
