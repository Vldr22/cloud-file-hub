package org.resume.s3filemanager.config;

import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

import java.util.Map;

/**
 * Передаёт MDC асинхронной задаче и очищает контекст после её выполнения.
 */
public class MdcTaskDecorator implements TaskDecorator {

    /**
     * Копирует MDC в задачу и очищает контекст потока после её завершения.
     */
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
