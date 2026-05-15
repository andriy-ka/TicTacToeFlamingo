package com.flamingo.session.config;

import java.util.concurrent.Executor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class AsyncConfig {

    public static final String SIMULATION_EXECUTOR_BEAN = "simulationExecutor";
    private static final String CORE_POOL_SIZE_PROPERTY = "${simulation.executor.core-pool-size:5}";
    private static final String MAX_POOL_SIZE_PROPERTY = "${simulation.executor.max-pool-size:10}";
    private static final String QUEUE_CAPACITY_PROPERTY = "${simulation.executor.queue-capacity:25}";
    private static final String THREAD_NAME_PREFIX = "simulation-";

    @Value(CORE_POOL_SIZE_PROPERTY)
    private int corePoolSize;

    @Value(MAX_POOL_SIZE_PROPERTY)
    private int maxPoolSize;

    @Value(QUEUE_CAPACITY_PROPERTY)
    private int queueCapacity;

    @Bean(SIMULATION_EXECUTOR_BEAN)
    public Executor simulationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix(THREAD_NAME_PREFIX);
        executor.initialize();
        return executor;
    }
}
