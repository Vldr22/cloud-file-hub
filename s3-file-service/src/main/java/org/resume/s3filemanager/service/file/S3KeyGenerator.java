package org.resume.s3filemanager.service.file;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.UUID;

/**
 * Создаёт уникальные ключи S3 на основе UUID, сохраняя расширение исходного файла.
 * Если расширение отсутствует, используется {@code tmp}.
 */
@Component
public class S3KeyGenerator {

    private static final String DEFAULT_EXTENSION = "tmp";
    private static final String EXTENSION_SEPARATOR = ".";

    /**
     * Возвращает UUID-ключ с расширением исходного файла.
     */
    public String generate(String originalFilename) {
        return UUID.randomUUID() + EXTENSION_SEPARATOR + resolveExtension(originalFilename);
    }

    private String resolveExtension(String originalFilename) {
        String extension = StringUtils.getFilenameExtension(originalFilename);
        return StringUtils.hasText(extension) ? extension : DEFAULT_EXTENSION;
    }
}
