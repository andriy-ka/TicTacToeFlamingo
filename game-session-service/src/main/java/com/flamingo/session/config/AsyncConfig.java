package com.flamingo.session.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AsyncConfig {

    @Value("${simulation.executor.core-pool-size:5}")
    private int corePoolSize;

    @Value("${simulation.executor.max-pool-size:10}")
    private int maxPoolSize;

    @Bean("simulationExecutor")
    public Executor simulationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(25);
        executor.setThreadNamePrefix("simulation-");
        executor.initialize();
        return executor;
    }
}
