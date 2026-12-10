package org.resume.s3filemanager.service.file;


import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.common.properties.YandexStorageProperties;
import org.resume.s3filemanager.exception.S3YandexException;
import org.resume.s3filemanager.properties.FileDownloadProperties;
import org.springframework.http.ContentDisposition;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.net.URI;
import java.nio.charset.StandardCharsets;

/**
 * Выполняет операции с файлами в Yandex Object Storage через S3 API.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class YandexStorageService {

    private final S3Client yandexS3Client;
    private final S3Presigner yandexS3Presigner;
    private final YandexStorageProperties properties;
    private final FileDownloadProperties downloadProperties;

    /**
     * Загружает содержимое файла под заданным ключом.
     *
     * @throws S3YandexException если хранилище отклонило загрузку
     */
    public void uploadFileYandexS3(String uniqueFileName, byte[] bytes, String contentType) {
        try {
            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(properties.getBucketName())
                    .key(uniqueFileName)
                    .contentType(contentType)
                    .contentLength((long) bytes.length)
                    .build();

            yandexS3Client.putObject(request, RequestBody.fromBytes(bytes));

        } catch (S3Exception e) {
            log.error("S3 error uploading file: {}", uniqueFileName, e);
            throw new S3YandexException(e, uniqueFileName);
        }
    }

    /**
     * Подписывает ссылку для скачивания объекта с исходным именем файла.
     * Содержимое объекта при этом не загружается.
     */
    public URI createDownloadLink(String objectKey, String originalFileName) {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(originalFileName, StandardCharsets.UTF_8)
                .build();

        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(properties.getBucketName())
                .key(objectKey)
                .responseContentDisposition(disposition.toString())
                .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(downloadProperties.getLinkTtl())
                .getObjectRequest(getObjectRequest)
                .build();

        try {
            return URI.create(yandexS3Presigner.presignGetObject(presignRequest).url().toExternalForm());
        } catch (SdkException e) {
            log.error("S3 error signing download link for: {}", objectKey, e);
            throw new S3YandexException(e, objectKey);
        }
    }

    /**
     * Удаляет объект из хранилища.
     *
     * @throws S3YandexException если хранилище отклонило удаление
     */
    public void deleteFileYandexS3(String uniqueFileName) {
        try {
            DeleteObjectRequest request = DeleteObjectRequest.builder()
                    .bucket(properties.getBucketName())
                    .key(uniqueFileName)
                    .build();

            yandexS3Client.deleteObject(request);

        } catch (S3Exception e) {
            log.error("S3 error deleting file: {}", uniqueFileName, e);
            throw new S3YandexException(e, uniqueFileName);
        }
    }
}
