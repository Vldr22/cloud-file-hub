package org.resume.s3filemanager.service.file.strategy;

/**
 * Преобразует ошибку обработки файла в безопасное сообщение для ответа API.
 */
public interface ErrorResponseStrategy {

    /**
     * Формирует сообщение об ошибке для имени файла.
     */
    String handle(String originalFileName, Exception e);

    /**
     * Определяет, может ли стратегия обработать исключение.
     */
    boolean isSupport(Exception e);

}
