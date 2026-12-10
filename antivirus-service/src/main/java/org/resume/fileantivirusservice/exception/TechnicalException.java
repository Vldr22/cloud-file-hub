package org.resume.fileantivirusservice.exception;

/**
 * Техническая ошибка обработки, для которой Kafka может выполнить retry.
 */
public class TechnicalException extends RuntimeException {
    public TechnicalException(String message) {
        super(message);
    }

    public TechnicalException(String message, Throwable cause) {
        super(message, cause);
    }
}
