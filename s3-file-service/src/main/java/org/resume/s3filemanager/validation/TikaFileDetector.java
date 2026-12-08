package org.resume.s3filemanager.validation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/**
 * Определяет MIME-тип файла по содержимому с помощью Apache Tika.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TikaFileDetector {

    private final Tika tika;

    /**
     * Возвращает MIME-тип без параметров, определенный по содержимому файла.
     */
    public String detectContentType(byte[] fileBytes, String fileName) {
        String detectedType = normalizeContentType(tika.detect(fileBytes, fileName));
        log.debug("Detected content type: {} for file: {}", detectedType, fileName);
        return detectedType;
    }

    private String normalizeContentType(String contentType) {
        MediaType mediaType = MediaType.parseMediaType(contentType);
        return String.format("%s/%s", mediaType.getType(), mediaType.getSubtype());
    }
}
