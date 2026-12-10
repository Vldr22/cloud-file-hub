package org.resume.s3filemanager.service.file;

import com.github.javafaker.Faker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.resume.common.model.ScanStatus;
import org.resume.s3filemanager.BaseIntegrationTest;
import org.resume.s3filemanager.audit.AuditOperation;
import org.resume.s3filemanager.constant.ApiPaths;
import org.resume.s3filemanager.constant.MdcConstants;
import org.resume.s3filemanager.entity.AuditLog;
import org.resume.s3filemanager.entity.FileMetadata;
import org.resume.s3filemanager.entity.User;
import org.resume.s3filemanager.enums.FileUploadStatus;
import org.resume.s3filemanager.enums.UserRole;
import org.resume.s3filemanager.enums.UserStatus;
import org.resume.s3filemanager.repository.AuditLogRepository;
import org.resume.s3filemanager.repository.FileMetadataRepository;
import org.resume.s3filemanager.repository.UserRepository;
import org.resume.s3filemanager.security.AuthenticatedUser;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyExistsException;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("FileFacadeService - загрузка, скачивание, удаление файлов и аудит")
class FileFacadeServiceIT extends BaseIntegrationTest {

    private static final Faker FAKER = new Faker();
    private static final String BUCKET = "test-bucket";

    @Autowired
    private FileFacadeService fileFacadeService;

    @Autowired
    private FileMetadataRepository fileMetadataRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private S3Client yandexS3Client;

    @Autowired
    private WebApplicationContext webApplicationContext;

    private User user;
    private AuthenticatedUser authenticatedUser;
    private MockMultipartFile multipartFile;

    @BeforeEach
    void setUp() throws IOException {
        fileMetadataRepository.deleteAll();
        auditLogRepository.deleteAll();
        userRepository.deleteAll();

        user = new User();
        user.setUsername(FAKER.name().username());
        user.setPassword(FAKER.internet().password());
        user.setRole(UserRole.ADMIN);
        user.setUploadStatus(FileUploadStatus.UNLIMITED);
        user.setStatus(UserStatus.ACTIVE);
        user = userRepository.save(user);
        authenticatedUser = new AuthenticatedUser(user.getUsername(), user.getRole());

        MDC.put(MdcConstants.REQUEST_ID, UUID.randomUUID().toString());
        MDC.put(MdcConstants.IP_ADDRESS, "127.0.0.1");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(authenticatedUser, null, List.of())
        );

        byte[] imageBytes = Objects.requireNonNull(getClass().getClassLoader()
                .getResourceAsStream("fixtures/java_black.png")).readAllBytes();

        multipartFile = new MockMultipartFile(
                "file",
                "java_black.png",
                "image/png",
                imageBytes
        );

        try {
            yandexS3Client.createBucket(CreateBucketRequest.builder().bucket(BUCKET).build());
        } catch (BucketAlreadyExistsException | BucketAlreadyOwnedByYouException e) {
            // бакет уже существует — ок
        }
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("uploadFile - сохраняет метаданные загруженного файла со статусом PENDING_SCAN")
    void uploadFile_shouldSavePendingScanMetadata_whenUploadSucceeds() {
        // given / when
        fileFacadeService.uploadFile(multipartFile, authenticatedUser);

        // then
        assertThat(fileMetadataRepository.findAll()).hasSize(1);

        FileMetadata saved = fileMetadataRepository.findAll().getFirst();

        assertThat(saved.getOriginalName()).isEqualTo("java_black.png");
        assertThat(saved.getScanStatus()).isEqualTo(ScanStatus.PENDING_SCAN);
        assertThat(saved.getUser().getId()).isEqualTo(user.getId());
    }

    @Test
    @DisplayName("download - возвращает редирект на подписанную ссылку, по которой доступны исходные байты")
    void download_shouldRedirectToFileInStorage_whenFileIsClean() throws Exception {
        // given
        fileFacadeService.uploadFile(multipartFile, authenticatedUser);
        String uniqueName = fileMetadataRepository.findAll().getFirst().getUniqueName();
        markAsClean(uniqueName);

        // when / then
        var result = MockMvcBuilders.webAppContextSetup(webApplicationContext).build()
                .perform(get(ApiPaths.FILES + "/{uniqueName}", uniqueName))
                .andExpect(status().isFound())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn();

        // then
        URI link = URI.create(result.getResponse().getHeader(HttpHeaders.LOCATION));
        HttpRequest request = HttpRequest.newBuilder(link).timeout(Duration.ofSeconds(5)).GET().build();
        try (HttpClient httpClient = HttpClient.newHttpClient()) {
            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body()).isEqualTo(multipartFile.getBytes());
        }
    }

    @Test
    @DisplayName("deleteFile - удаляет метаданные ранее загруженного файла")
    void deleteFile_shouldRemoveMetadata_whenFileExists() {
        // given
        fileFacadeService.uploadFile(multipartFile, authenticatedUser);
        String uniqueName = fileMetadataRepository.findAll().getFirst().getUniqueName();

        // when
        fileFacadeService.deleteFile(uniqueName, authenticatedUser);

        // then
        assertThat(fileMetadataRepository.findByUniqueName(uniqueName)).isEmpty();
    }

    @Test
    @DisplayName("Аудит - сохраняет записи загрузки, выдачи ссылки и удаления для пользователя")
    void audit_shouldSaveThreeUserRecords_whenFileLifecycleCompletes() {
        // given / when
        fileFacadeService.uploadFile(multipartFile, authenticatedUser);

        String uniqueName = fileMetadataRepository.findAll().getFirst().getUniqueName();
        markAsClean(uniqueName);

        fileFacadeService.createDownloadLink(uniqueName);
        fileFacadeService.deleteFile(uniqueName, authenticatedUser);

        // then
        await().atMost(5, TimeUnit.SECONDS).untilAsserted(() ->
                assertThat(auditLogRepository.findAll())
                        .extracting(AuditLog::getUsername, AuditLog::getOperation)
                        .containsExactlyInAnyOrder(
                                tuple(user.getUsername(), AuditOperation.FILE_UPLOAD),
                                tuple(user.getUsername(), AuditOperation.FILE_DOWNLOAD),
                                tuple(user.getUsername(), AuditOperation.FILE_DELETE)));
    }

    /**
     * Имитирует успешную антивирусную проверку: в тестах antivirus-service не запущен.
     */
    private void markAsClean(String uniqueName) {
        FileMetadata file = fileMetadataRepository.findByUniqueName(uniqueName).orElseThrow();
        file.setScanStatus(ScanStatus.CLEAN);
        fileMetadataRepository.save(file);
    }
}
