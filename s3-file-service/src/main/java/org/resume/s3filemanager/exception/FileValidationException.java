package org.resume.s3filemanager.exception;

import lombok.Getter;
import org.resume.s3filemanager.enums.FileValidationErrorType;
import org.resume.s3filemanager.validation.FileValidationError;

/**
 * Останавливает одиночную загрузку файла, который не прошёл валидацию.
 */
@Getter
public class FileValidationException extends RuntimeException {
    private final FileValidationErrorType type;

    private FileValidationException(FileValidationError error) {
        super(error.message());
        this.type = error.type();
    }

    /**
     * Создаёт исключение с типом и сообщением ошибки валидации.
     */
    public static FileValidationException forError(FileValidationError error) {
        return new FileValidationException(error);
    }
}
