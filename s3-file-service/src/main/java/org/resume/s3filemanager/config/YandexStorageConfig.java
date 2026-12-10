package org.resume.s3filemanager.config;


import lombok.RequiredArgsConstructor;
import org.resume.common.properties.YandexStorageProperties;
import org.resume.s3filemanager.properties.FileDownloadProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

/**
 * Настраивает подключение к Yandex Object Storage и подпись ссылок на скачивание.
 */
@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties({YandexStorageProperties.class, FileDownloadProperties.class})
public class YandexStorageConfig {

    private static final S3Configuration PATH_STYLE_CONFIGURATION = S3Configuration.builder()
            .pathStyleAccessEnabled(true)
            .build();

    private final YandexStorageProperties properties;
    private final FileDownloadProperties downloadProperties;

    /**
     * Создаёт S3-клиент с параметрами подключения из настроек приложения.
     */
    @Bean
    public S3Client yandexS3Client() {
        return S3Client.builder()
                .credentialsProvider(credentialsProvider())
                .endpointOverride(URI.create(properties.getEndpoint()))
                .region(Region.of(properties.getRegion()))
                .serviceConfiguration(PATH_STYLE_CONFIGURATION)
                .build();
    }

    @Bean
    public S3Presigner yandexS3Presigner() {
        return S3Presigner.builder()
                .credentialsProvider(credentialsProvider())
                .endpointOverride(downloadProperties.getEndpoint())
                .region(Region.of(properties.getRegion()))
                .serviceConfiguration(PATH_STYLE_CONFIGURATION)
                .build();
    }

    private StaticCredentialsProvider credentialsProvider() {
        return StaticCredentialsProvider.create(
                AwsBasicCredentials.create(properties.getAccessKey(), properties.getSecretKey())
        );
    }

}
