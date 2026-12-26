/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.user;

import com.fasterxml.jackson.annotation.JsonProperty;

public record LoginData(@JsonProperty("access_token") String accessToken, UserRead user) {}
