package org.resume.s3filemanager.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import lombok.RequiredArgsConstructor;
import org.resume.s3filemanager.constant.ValidationMessages;
import org.resume.s3filemanager.properties.FileUploadProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.Optional;

/**
 * Проверяет, что пакет файлов не пуст и не превышает настроенный лимит.
 */
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties({FileUploadProperties.class})
public class FileBatchValidator implements ConstraintValidator<ValidBatchSize, MultipartFile[]> {

    private final FileUploadProperties fileUploadProperties;

    @Override
    public boolean isValid(MultipartFile[] files, ConstraintValidatorContext context) {
        Optional<String> error = validateBatch(files);
        return error.map(s -> ConstraintValidatorUtils.addViolation(context, s)).orElse(true);
    }

    /**
     * Возвращает ошибку, если пакет пуст или превышает настроенный лимит.
     */
    private Optional<String> validateBatch(MultipartFile[] files) {

        if (files == null || files.length == 0) {
            return Optional.of(ValidationMessages.FILE_EMPTY);
        }

        if (files.length > fileUploadProperties.getMaxBatchSize()) {
            return Optional.of(String.format(
                    ValidationMessages.MAX_FILES_EXCEEDED,
                    fileUploadProperties.getMaxBatchSize()
            ));
        }

        return Optional.empty();
    }

}
