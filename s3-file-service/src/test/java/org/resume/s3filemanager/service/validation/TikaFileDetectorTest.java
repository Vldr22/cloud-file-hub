package org.resume.s3filemanager.service.validation;

import org.apache.tika.Tika;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.resume.s3filemanager.validation.TikaFileDetector;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TikaFileDetector - определение реального типа файла по сигнатуре")
class TikaFileDetectorTest {


    private static final byte[] PDF_MAGIC_BYTES = {0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E};
    private static final byte[] PNG_MAGIC_BYTES = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

    private TikaFileDetector tikaFileDetector;

    @BeforeEach
    void setUp() {
        tikaFileDetector = new TikaFileDetector(new Tika());
    }

    @Test
    @DisplayName("detectContentType - определяет MIME-тип PDF по сигнатуре")
    void detectContentType_shouldReturnPdfMimeType_whenBytesHavePdfSignature() {
        // given / when
        String detected = tikaFileDetector.detectContentType(PDF_MAGIC_BYTES, "document.pdf");

        // then
        assertThat(detected).isEqualTo("application/pdf");
    }

    @Test
    @DisplayName("detectContentType - определяет MIME-тип PNG по сигнатуре")
    void detectContentType_shouldReturnPngMimeType_whenBytesHavePngSignature() {
        // given / when
        String detected = tikaFileDetector.detectContentType(PNG_MAGIC_BYTES, "image.png");

        // then
        assertThat(detected).isEqualTo("image/png");
    }

    @Test
    @DisplayName("detectContentType - определяет MIME-тип PNG при расширении PDF")
    void detectContentType_shouldReturnPngMimeType_whenPngHasPdfExtension() {
        // given / when
        String detected = tikaFileDetector.detectContentType(PNG_MAGIC_BYTES, "document.pdf");

        // then
        assertThat(detected).isEqualTo("image/png");
    }
}
