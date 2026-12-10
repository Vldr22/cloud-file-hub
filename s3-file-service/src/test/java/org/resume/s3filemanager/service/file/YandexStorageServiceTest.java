package org.resume.s3filemanager.service.file;

import com.github.javafaker.Faker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.common.properties.YandexStorageProperties;
import org.resume.s3filemanager.exception.S3YandexException;
import org.resume.s3filemanager.properties.FileDownloadProperties;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("YandexStorageService - операции с объектами и ссылками в S3")
class YandexStorageServiceTest {

    private static final Faker FAKER = new Faker();

    @Mock
    private S3Client yandexS3Client;

    @Mock
    private S3Presigner yandexS3Presigner;

    @Mock
    private FileDownloadProperties downloadProperties;

    @Mock
    private YandexStorageProperties properties;

    @InjectMocks
    private YandexStorageService storageService;

    private String fileName;
    private byte[] content;
    private String contentType;

    @BeforeEach
    void setUp() {
        fileName = FAKER.file().fileName();
        content = FAKER.lorem().sentence().getBytes();
        contentType = "text/plain";

        when(properties.getBucketName()).thenReturn("test-bucket");
    }

    @Test
    @DisplayName("uploadFileYandexS3 - преобразует ошибку загрузки в S3YandexException")
    void uploadFileYandexS3_shouldThrowS3YandexException_whenUploadFails() {
        // given
        when(yandexS3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(S3Exception.builder().message("S3 error").build());

        // when / then
        assertThatThrownBy(() -> storageService.uploadFileYandexS3(fileName, content, contentType))
                .isInstanceOf(S3YandexException.class);
    }

    @Test
    @DisplayName("createDownloadLink - преобразует ошибку подписи ссылки в S3YandexException")
    void createDownloadLink_shouldThrowS3YandexException_whenSigningFails() {
        // given
        when(downloadProperties.getLinkTtl()).thenReturn(Duration.ofMinutes(1));
        when(yandexS3Presigner.presignGetObject(any(GetObjectPresignRequest.class)))
                .thenThrow(SdkClientException.create("Signing error"));

        // when / then
        assertThatThrownBy(() -> storageService.createDownloadLink(fileName, "document.txt"))
                .isInstanceOf(S3YandexException.class);
    }

    @Test
    @DisplayName("deleteFileYandexS3 - преобразует ошибку удаления в S3YandexException")
    void deleteFileYandexS3_shouldThrowS3YandexException_whenDeletionFails() {
        // given
        when(yandexS3Client.deleteObject(any(DeleteObjectRequest.class)))
                .thenThrow(S3Exception.builder().message("S3 error").build());

        // when / then
        assertThatThrownBy(() -> storageService.deleteFileYandexS3(fileName))
                .isInstanceOf(S3YandexException.class);
    }
}
