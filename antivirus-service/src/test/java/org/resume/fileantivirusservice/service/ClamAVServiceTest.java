package org.resume.fileantivirusservice.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.common.model.FileScanResult;
import org.resume.common.model.ScanStatus;
import org.resume.fileantivirusservice.exception.ClamAvScanException;
import xyz.capybara.clamav.ClamavClient;
import xyz.capybara.clamav.commands.scan.result.ScanResult;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ClamAVService - обработка результатов сканирования")
class ClamAVServiceTest {

    @Mock
    private ClamavClient clamavClient;

    @InjectMocks
    private ClamAVService clamAVService;

    @Test
    @DisplayName("scanFile - возвращает CLEAN для результата OK")
    void scanFile_shouldReturnClean_whenClamAVReportsOk() {
        // given
        InputStream content = InputStream.nullInputStream();
        when(clamavClient.scan(content)).thenReturn(ScanResult.OK.INSTANCE);

        // when
        FileScanResult result = clamAVService.scanFile("clean.txt", content);

        // then
        assertThat(result.getStatus()).isEqualTo(ScanStatus.CLEAN);
        assertThat(result.getVirusName()).isNull();
    }

    @Test
    @DisplayName("scanFile - возвращает INFECTED с именем обнаруженной сигнатуры")
    void scanFile_shouldReturnInfectedWithSignatureName_whenClamAVFindsVirus() {
        // given
        InputStream content = InputStream.nullInputStream();
        String signatureName = "Eicar-Test-Signature";
        when(clamavClient.scan(content)).thenReturn(new ScanResult.VirusFound(Map.of("stream", List.of(signatureName))));

        // when
        FileScanResult result = clamAVService.scanFile("eicar.com", content);

        // then
        assertThat(result.getStatus()).isEqualTo(ScanStatus.INFECTED);
        assertThat(result.getVirusName()).isEqualTo(signatureName);
    }

    @Test
    @DisplayName("scanFile - сохраняет причину сбоя клиента в ClamAvScanException")
    void scanFile_shouldWrapClientFailure_whenClamAVScanFails() {
        // given
        InputStream content = InputStream.nullInputStream();
        var clientFailure = new IllegalStateException("ClamAV connection failed");
        when(clamavClient.scan(content)).thenThrow(clientFailure);

        // when / then
        assertThatThrownBy(() -> clamAVService.scanFile("file.txt", content))
                .isInstanceOf(ClamAvScanException.class)
                .hasCause(clientFailure);
    }
}
