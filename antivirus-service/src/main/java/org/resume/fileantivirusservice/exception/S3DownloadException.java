package org.resume.fileantivirusservice.exception;

/**
 * Техническая ошибка при загрузке файла из S3.
 */
public class S3DownloadException extends TechnicalException {
    public S3DownloadException(String message, Throwable cause) {
        super(message, cause);
    }
}
