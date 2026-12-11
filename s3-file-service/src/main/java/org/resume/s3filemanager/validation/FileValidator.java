package org.resume.s3filemanager.validation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.s3filemanager.constant.ValidationMessages;
import org.resume.s3filemanager.enums.FileValidationErrorType;
import org.resume.s3filemanager.properties.UploadProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Optional;

/**
 * Проверяет размер, расширение и фактический тип файла по содержимому.
 * Заявленный клиентом MIME-тип не используется.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(UploadProperties.class)
public class FileValidator {

    private final TikaFileDetector tikaFileDetector;
    private final UploadProperties uploadProperties;

    /**
     * Проверяет файл и возвращает тип и сообщение обнаруженной ошибки.
     */
    public Optional<FileValidationError> validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return Optional.of(new FileValidationError(
                    FileValidationErrorType.INVALID_FILE,
                    ValidationMessages.FILE_EMPTY)
            );
        }

        if (file.getSize() > uploadProperties.getMaxFileSize().toBytes()) {
            return Optional.of(new FileValidationError(
                    FileValidationErrorType.SIZE_EXCEEDED,
                    ValidationMessages.FILE_SIZE_EXCEEDED)
            );
        }

        String filename = file.getOriginalFilename();
        if (filename == null || filename.isBlank()) {
            return Optional.of(new FileValidationError(
                    FileValidationErrorType.INVALID_FILE,
                    ValidationMessages.FILE_TYPE_UNKNOWN)
            );
        }

        String extension = StringUtils.getFilenameExtension(filename);
        if (extension == null || extension.isBlank()) {
            return Optional.of(new FileValidationError(
                    FileValidationErrorType.INVALID_FILE,
                    ValidationMessages.FILE_TYPE_UNKNOWN));
        }
        extension = extension.toLowerCase();

        if (!AllowedFileType.isExtensionAllowed(extension)) {
            return Optional.of(new FileValidationError(
                    FileValidationErrorType.INVALID_FILE,
                    String.format(ValidationMessages.FILE_EXTENSION_NOT_ALLOWED, extension))
            );
        }

        try {
            byte[] fileBytes = file.getBytes();
            String detectedType = tikaFileDetector.detectContentType(fileBytes, filename);

            if (!AllowedFileType.isAllowed(extension, detectedType)) {
                return Optional.of(new FileValidationError(FileValidationErrorType.INVALID_FILE,
                        String.format(ValidationMessages.FILE_TYPE_NOT_ALLOWED, extension, detectedType)
                ));
            }

            return Optional.empty();

        } catch (IOException e) {
            log.error("Error reading file: {}", filename, e);
            return Optional.of(new FileValidationError(
                    FileValidationErrorType.INVALID_FILE,
                    ValidationMessages.FILE_PROCESSING_ERROR)
            );
        } catch (Exception e) {
            log.error("Unexpected error during validation: {}", filename, e);
            return Optional.of(new FileValidationError(
                    FileValidationErrorType.INVALID_FILE,
                    ValidationMessages.FILE_PROCESSING_ERROR)
            );
        }
    }
}
