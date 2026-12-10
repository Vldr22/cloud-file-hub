package org.resume.s3filemanager.exception;

import org.resume.s3filemanager.constant.ErrorMessages;

/**
 * Сигнализирует, что пользователь исчерпал лимит загрузки файлов.
 */
public class FileUploadLimitException extends RuntimeException {
    public FileUploadLimitException() {
        super(ErrorMessages.FILE_ALREADY_BEEN_UPLOADED);
    }
}
