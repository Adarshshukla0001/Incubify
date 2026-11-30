package com.its.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on @Async (e-mail sending) and @Scheduled (expiring unpaid reservations, daily maintenance). */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncSchedulingConfig {
}
