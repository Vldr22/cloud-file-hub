package org.resume.s3filemanager.properties;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

/**
 * Настройки допустимого размера загружаемого файла.
 */
@Getter
@Validated
@RequiredArgsConstructor
@ConfigurationProperties(prefix = "app.upload")
public class UploadProperties {
    @NotNull
    private final DataSize maxFileSize;

    /**
     * Проверяет, что настроенный лимит больше нуля.
     */
    @AssertTrue
    public boolean isMaxFileSizePositive() {
        return maxFileSize != null && maxFileSize.toBytes() > 0;
    }
}
