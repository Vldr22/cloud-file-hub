package org.resume.fileantivirusservice.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.resume.common.model.FileScanResult;
import org.resume.common.model.ScanStatus;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ClamAVService - сканирование файлов через реальный ClamAV")
class ClamAVServiceIT extends BaseClamAVIntegrationTest {

    private static final String CLEAN_FIXTURE = "/fixtures/clean.txt";
    private static final String EICAR_FIXTURE = "/fixtures/eicar.com";

    @Test
    @DisplayName("scanFile - возвращает CLEAN для обычного файла")
    void scanFile_shouldReturnClean_whenFileContainsOrdinaryText() throws IOException {
        // given
        try (InputStream content = Objects.requireNonNull(getClass().getResourceAsStream(CLEAN_FIXTURE), CLEAN_FIXTURE)) {
            // when
            FileScanResult result = clamAVService.scanFile("clean.txt", content);

            // then
            assertThat(result.getStatus()).isEqualTo(ScanStatus.CLEAN);
        }
    }

    @Test
    @DisplayName("scanFile - возвращает INFECTED для тестовой сигнатуры EICAR")
    void scanFile_shouldReturnInfected_whenFileContainsEicarSignature() throws IOException {
        // given
        try (InputStream content = Objects.requireNonNull(getClass().getResourceAsStream(EICAR_FIXTURE), EICAR_FIXTURE)) {
            // when
            FileScanResult result = clamAVService.scanFile("eicar.com", content);

            // then
            assertThat(result.getStatus()).isEqualTo(ScanStatus.INFECTED);
        }
    }
}
