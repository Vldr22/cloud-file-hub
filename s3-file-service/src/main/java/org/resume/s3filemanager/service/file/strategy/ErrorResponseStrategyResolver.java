package org.resume.s3filemanager.service.file.strategy;

import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Выбирает стратегию ответа по типу исключения и использует общую для остальных ошибок.
 */
@Component
public class ErrorResponseStrategyResolver {

    private final List<ErrorResponseStrategy> strategies;

    public ErrorResponseStrategyResolver(List<ErrorResponseStrategy> strategies) {
        this.strategies = strategies;
    }

    /**
     * Возвращает первую подходящую стратегию или обработчик общей ошибки.
     */
    public ErrorResponseStrategy getStrategy(Exception e) {
        return strategies.stream()
                .filter(s -> s.isSupport(e))
                .findFirst()
                .orElseGet(DefaultErrorStrategy::new);
    }

}
