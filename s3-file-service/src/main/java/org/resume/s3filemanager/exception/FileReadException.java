package org.resume.s3filemanager.exception;

import lombok.Getter;

/**
 * Сигнализирует, что содержимое файла не удалось прочитать.
 */
@Getter
public class FileReadException extends RuntimeException {

    private final String originalFileName;

    public FileReadException(Throwable cause, String originalFileName) {
        super(cause);
        this.originalFileName = originalFileName;
    }
}
