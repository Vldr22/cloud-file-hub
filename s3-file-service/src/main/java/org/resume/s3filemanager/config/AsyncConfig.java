package org.resume.s3filemanager.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Конфиг для асинхронного выполнения задач в приложении.
 * <p>
 * Создаёт ThreadPoolTaskExecutor с подключённым {@link MdcTaskDecorator} для безопасной передачи MDC
 * в асинхронные потоки.
 */
@EnableAsync
@Configuration
public class AsyncConfig {

    /**
     * Имя бина executor'а для явной ссылки из {@code @Async}.
     */
    public static final String EXECUTOR_BEAN_NAME = "asyncExecutor";

    private static final int CORE_POOL_SIZE = 5;
    private static final int MAX_POOL_SIZE = 20;
    private static final int QUEUE_CAPACITY = 50;
    private static final int AWAIT_TERMINATION_SECONDS = 30;
    private static final String THREAD_NAME_PREFIX = "async-";

    /**
     * Создаёт executor с передачей MDC; очередь дорабатывается при остановке приложения.
     */
    @Bean(EXECUTOR_BEAN_NAME)
    public ThreadPoolTaskExecutor asyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(CORE_POOL_SIZE);
        executor.setMaxPoolSize(MAX_POOL_SIZE);
        executor.setQueueCapacity(QUEUE_CAPACITY);
        executor.setThreadNamePrefix(THREAD_NAME_PREFIX);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(AWAIT_TERMINATION_SECONDS);

        executor.setTaskDecorator(new MdcTaskDecorator());

        executor.initialize();
        return executor;
    }

}
