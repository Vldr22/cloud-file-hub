package org.resume.fileantivirusservice.exception;

/**
 * Ошибка выполнения антивирусной проверки через ClamAV.
 */
public class ClamAvScanException extends TechnicalException {
    public ClamAvScanException(String message, Throwable cause) {
        super(message, cause);
    }
}
