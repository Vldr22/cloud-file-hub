package org.resume.s3filemanager.service.file;

import com.github.javafaker.Faker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.resume.s3filemanager.BaseIntegrationTest;
import org.springframework.beans.factory.annotation.Autowired;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.IOException;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("YandexStorageService - загрузка и удаление объектов через S3Mock")
class YandexStorageServiceIT extends BaseIntegrationTest {

    private static final Faker FAKER = new Faker();
    private static final String BUCKET = "test-bucket";
    private static final String ORIGINAL_FILENAME = "document.txt";

    @Autowired
    private YandexStorageService storageService;

    @Autowired
    private S3KeyGenerator s3KeyGenerator;

    @Autowired
    private S3Client yandexS3Client;

    private String fileName;
    private byte[] content;
    private String contentType;

    @BeforeEach
    void setUp() {
        fileName = s3KeyGenerator.generate(ORIGINAL_FILENAME);
        content = FAKER.lorem().sentence().getBytes();
        contentType = "text/plain";

        try {
            yandexS3Client.createBucket(CreateBucketRequest.builder().bucket(BUCKET).build());
        } catch (BucketAlreadyExistsException | BucketAlreadyOwnedByYouException e) {
            // бакет уже существует — ок
        }
    }

    @Test
    @DisplayName("uploadFileYandexS3 - сохраняет исходные байты PNG")
    void uploadFileYandexS3_shouldPreserveBytes_whenUploadingPng() throws IOException {
        // given
        byte[] imageBytes = Objects.requireNonNull(
                getClass().getResourceAsStream("/fixtures/java_black.png")).readAllBytes();

        // when
        storageService.uploadFileYandexS3(fileName, imageBytes, "image/png");

        // then
        byte[] downloaded = readStoredFile();
        assertThat(downloaded).isEqualTo(imageBytes);
    }

    @Test
    @DisplayName("uploadFileYandexS3 - сохраняет исходные байты текстового файла")
    void uploadFileYandexS3_shouldPreserveBytes_whenUploadingText() {
        // given / when
        storageService.uploadFileYandexS3(fileName, content, contentType);

        // then
        byte[] downloaded = readStoredFile();

        assertThat(downloaded).isEqualTo(content);
    }

    @Test
    @DisplayName("deleteFileYandexS3 - удаляет ранее загруженный объект")
    void deleteFileYandexS3_shouldRemoveObject_whenObjectExists() {
        // given
        storageService.uploadFileYandexS3(fileName, content, contentType);

        // when
        storageService.deleteFileYandexS3(fileName);

        // then
        assertThatThrownBy(this::readStoredFile).isInstanceOf(NoSuchKeyException.class);
    }

    private byte[] readStoredFile() {
        return yandexS3Client.getObjectAsBytes(request -> request.bucket(BUCKET).key(fileName)).asByteArray();
    }
}
