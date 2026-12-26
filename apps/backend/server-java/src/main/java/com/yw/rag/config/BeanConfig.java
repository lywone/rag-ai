/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.config;

import com.yw.rag.common.SseEmitterSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class BeanConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 流式接口使用虚拟线程承载阻塞式模型调用，避免占用 Tomcat 工作线程。
     */
    @Bean(destroyMethod = "shutdown")
    public ExecutorService streamingExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    @Bean
    public SseEmitterSupport sseEmitterSupport(ObjectMapper objectMapper) {
        return new SseEmitterSupport(objectMapper);
    }
}
