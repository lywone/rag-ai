/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.user;

public record UserRead(long id, String username) {

    public static UserRead of(UserEntity entity) {
        return new UserRead(entity.getId(), entity.getUsername());
    }
}
