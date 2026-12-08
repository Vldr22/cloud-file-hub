package org.resume.s3filemanager.config;

import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

import java.util.Map;

/**
 * Декоратор задач для Spring @Async.
 * <p>
 * Передаёт MDC (requestId, ip) в асинхронный поток.
 * <p>
 * После завершения задачи контекст ОЧИЩАЕТСЯ, чтобы избежать утечек.
 */
public class MdcTaskDecorator implements TaskDecorator {

    @Override
    public Runnable decorate(Runnable runnable) {
        Map<String, String> contextMap = MDC.getCopyOfContextMap();

        return () -> {
            setMdcContext(contextMap);
            try {
                runnable.run();
            } finally {
                clearMdcContext();
            }
        };
    }

    private void setMdcContext(Map<String, String> contextMap) {
        if (contextMap != null) {
            MDC.setContextMap(contextMap);
        }
    }

    private void clearMdcContext() {
        MDC.clear();
    }
}
