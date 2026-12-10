package org.resume.s3filemanager.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.s3filemanager.constant.ValidationMessages;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Optional;

/**
 * Проверяет расширение файла и его фактический тип по содержимому.
 * Заявленный клиентом MIME-тип не используется.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FileValidator implements ConstraintValidator<ValidFile, MultipartFile> {

    private final TikaFileDetector tikaFileDetector;

    @Override
    public boolean isValid(MultipartFile file, ConstraintValidatorContext context) {
        Optional<String> error = validateFile(file);
        return error.map(s -> ConstraintValidatorUtils.addViolation(context, s)).orElse(true);
    }

    /**
     * Проверяет файл и возвращает сообщение, если загрузка недопустима.
     */
    public Optional<String> validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return Optional.of(ValidationMessages.FILE_EMPTY);
        }

        String filename = file.getOriginalFilename();
        if (filename == null || filename.isBlank()) {
            return Optional.of(ValidationMessages.FILE_TYPE_UNKNOWN);
        }

        String extension = StringUtils.getFilenameExtension(filename);
        if (extension == null || extension.isBlank()) {
            return Optional.of(ValidationMessages.FILE_TYPE_UNKNOWN);
        }
        extension = extension.toLowerCase();

        if (!AllowedFileType.isExtensionAllowed(extension)) {
            return Optional.of(String.format(ValidationMessages.FILE_EXTENSION_NOT_ALLOWED, extension));
        }

        try {
            byte[] fileBytes = file.getBytes();
            String detectedType = tikaFileDetector.detectContentType(fileBytes, filename);

            if (!AllowedFileType.isAllowed(extension, detectedType)) {
                return Optional.of(
                        String.format(ValidationMessages.FILE_TYPE_NOT_ALLOWED, extension, detectedType)
                );
            }

            return Optional.empty();

        } catch (IOException e) {
            log.error("Error reading file: {}", filename, e);
            return Optional.of(ValidationMessages.FILE_PROCESSING_ERROR);
        } catch (Exception e) {
            log.error("Unexpected error during validation: {}", filename, e);
            return Optional.of(ValidationMessages.FILE_PROCESSING_ERROR);
        }
    }
}
