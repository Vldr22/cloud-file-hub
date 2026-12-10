package org.resume.fileantivirusservice.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.common.model.FileScanResult;
import org.resume.common.model.FileUploadEvent;
import org.resume.common.model.ScanStatus;
import org.resume.fileantivirusservice.exception.ClamAvScanException;
import org.resume.fileantivirusservice.producer.FileScanResultProducer;

import java.io.IOException;
import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("FileOrchestrationService - скачивание файла, сканирование и публикация результата")
class FileOrchestrationServiceTest {

    private static final String FILE_KEY = "document.pdf";

    @Mock
    private S3YandexService s3YandexService;

    @Mock
    private ClamAVService clamAVService;

    @Mock
    private FileScanResultProducer fileScanResultProducer;

    @Mock
    private InputStream fileStream;

    @InjectMocks
    private FileOrchestrationService fileOrchestrationService;

    private final FileUploadEvent uploadEvent = FileUploadEvent.builder()
            .fileId(1L)
            .s3Key(FILE_KEY)
            .build();

    @Test
    @DisplayName("processFileUpload - закрывает поток после сканирования и публикует результат")
    void processFileUpload_shouldPublishResultAfterClosingStream_whenScanSucceeds() throws IOException {
        // given
        FileScanResult scanResult = FileScanResult.builder()
                .s3Key(FILE_KEY)
                .status(ScanStatus.CLEAN)
                .build();
        when(s3YandexService.downloadFile(FILE_KEY)).thenReturn(fileStream);
        when(clamAVService.scanFile(FILE_KEY, fileStream)).thenReturn(scanResult);

        // when
        fileOrchestrationService.processFileUpload(uploadEvent);

        // then
        InOrder inOrder = inOrder(clamAVService, fileStream, fileScanResultProducer);
        inOrder.verify(clamAVService).scanFile(FILE_KEY, fileStream);
        inOrder.verify(fileStream).close();
        inOrder.verify(fileScanResultProducer).sendScanResult(scanResult);
    }

    @Test
    @DisplayName("processFileUpload - закрывает поток и пропускает публикацию при сбое сканирования")
    void processFileUpload_shouldCloseStreamWithoutPublishing_whenScanFails() throws IOException {
        // given
        var scanFailure = new ClamAvScanException("ClamAV unavailable", new IOException("Connection failed"));
        when(s3YandexService.downloadFile(FILE_KEY)).thenReturn(fileStream);
        when(clamAVService.scanFile(FILE_KEY, fileStream)).thenThrow(scanFailure);

        // when / then
        assertThatThrownBy(() -> fileOrchestrationService.processFileUpload(uploadEvent)).isSameAs(scanFailure);

        verify(fileStream).close();
        verifyNoInteractions(fileScanResultProducer);
    }
}
