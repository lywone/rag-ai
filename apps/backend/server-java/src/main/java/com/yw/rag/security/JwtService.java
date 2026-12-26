/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.security;

import com.yw.rag.common.AppException;
import com.yw.rag.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;

public class JwtService {

    private final SecretKey key;
    private final long expiresInSeconds;

    public JwtService(AppProperties appProperties) {
        String secret = appProperties.jwtSecret();
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("JWT_SECRET 长度不能少于 32 个字符");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiresInSeconds = appProperties.jwtExpiresInSeconds();
    }

    public String createAccessToken(long userId, String username) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expiresInSeconds)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public long parseUserId(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            String subject = claims.getSubject();
            if (subject == null || !subject.chars().allMatch(Character::isDigit)) {
                throw new AppException.Unauthorized("登录状态已失效");
            }
            return Long.parseLong(subject);
        } catch (AppException.Unauthorized exception) {
            throw exception;
        } catch (Exception exception) {
            throw new AppException.Unauthorized("登录状态已失效");
        }
    }
}
