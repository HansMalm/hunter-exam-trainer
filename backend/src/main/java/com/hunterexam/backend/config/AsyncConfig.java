package com.hunterexam.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Turns on {@code @Async}, so a method can run on Spring Boot's background
 * thread pool instead of the request thread. Used to send password reset
 * emails after the request has been answered.
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}
