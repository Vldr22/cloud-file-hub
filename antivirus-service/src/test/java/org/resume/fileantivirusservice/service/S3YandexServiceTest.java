package org.resume.fileantivirusservice.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.common.properties.YandexStorageProperties;
import org.resume.fileantivirusservice.constant.ErrorMessages;
import org.resume.fileantivirusservice.exception.S3DownloadException;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("S3YandexService - скачивание файлов для сканирования")
class S3YandexServiceTest {

    private static final String BUCKET = "test-bucket";
    private static final String FILE_KEY = "document.pdf";
    private static final GetObjectRequest DOWNLOAD_REQUEST = GetObjectRequest.builder()
            .bucket(BUCKET)
            .key(FILE_KEY)
            .build();

    @Mock
    private S3Client yandexS3Client;

    @Mock
    private YandexStorageProperties yandexStorageProperties;

    @Mock
    private ResponseInputStream<GetObjectResponse> objectStream;

    @InjectMocks
    private S3YandexService s3YandexService;

    @Test
    @DisplayName("downloadFile - возвращает поток объекта из настроенного бакета по ключу")
    void downloadFile_shouldReturnObjectStream_whenS3ReturnsRequestedObject() {
        // given
        when(yandexStorageProperties.getBucketName()).thenReturn(BUCKET);
        when(yandexS3Client.getObject(DOWNLOAD_REQUEST)).thenReturn(objectStream);

        // when
        InputStream result = s3YandexService.downloadFile(FILE_KEY);

        // then
        assertThat(result).isSameAs(objectStream);
    }

    @Test
    @DisplayName("downloadFile - преобразует ошибку S3 и сохраняет исходную причину")
    void downloadFile_shouldWrapS3Exception_whenDownloadFails() {
        // given
        var failure = S3Exception.builder().message("S3 unavailable").build();
        when(yandexStorageProperties.getBucketName()).thenReturn(BUCKET);
        when(yandexS3Client.getObject(DOWNLOAD_REQUEST)).thenThrow(failure);

        // when / then
        assertThatThrownBy(() -> s3YandexService.downloadFile(FILE_KEY))
                .isInstanceOf(S3DownloadException.class)
                .hasMessage(ErrorMessages.S3_SERVICE_UNAVAILABLE)
                .hasCause(failure);
    }
}
