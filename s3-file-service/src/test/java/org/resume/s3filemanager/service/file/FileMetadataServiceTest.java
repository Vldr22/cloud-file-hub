package org.resume.s3filemanager.service.file;

import com.github.javafaker.Faker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.common.model.ScanStatus;
import org.resume.s3filemanager.entity.FileMetadata;
import org.resume.s3filemanager.entity.User;
import org.resume.s3filemanager.enums.FileUploadStatus;
import org.resume.s3filemanager.exception.FileNotFoundException;
import org.resume.s3filemanager.repository.FileMetadataRepository;
import org.resume.s3filemanager.service.auth.UserService;
import org.resume.s3filemanager.service.kafka.OutboxService;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FileMetadataService - управление метаданными файлов")
class FileMetadataServiceTest {

    private static final Faker FAKER = new Faker();
    private static final String DETECTED_TYPE = "application/pdf";

    @Mock
    private FileMetadataRepository fileMetadataRepository;

    @Mock
    private FilePermissionService fileUploadPermissionService;

    @Mock
    private UserService userService;

    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private FileMetadataService fileMetadataService;

    private User user;
    private FileMetadata fileMetadata;
    private MockMultipartFile multipartFile;
    private String uniqueName;
    private String fileHash;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(FAKER.number().randomNumber());
        user.setUsername(FAKER.name().username());

        uniqueName = FAKER.internet().uuid() + ".pdf";
        fileHash = FAKER.internet().uuid();

        fileMetadata = new FileMetadata();
        fileMetadata.setUniqueName(uniqueName);
        fileMetadata.setOriginalName(FAKER.file().fileName());
        fileMetadata.setType("application/pdf");
        fileMetadata.setSize(FAKER.number().numberBetween(1L, 10_000_000L));
        fileMetadata.setFileHash(fileHash);
        fileMetadata.setUser(user);

        multipartFile = new MockMultipartFile(
                "file",
                FAKER.file().fileName(null, null, "pdf", null),
                "application/pdf",
                FAKER.lorem().characters(10).getBytes());
    }

    @Test
    @DisplayName("saveDatabaseMetadata - сохраняет определённый MIME-тип при отличающемся Content-Type клиента")
    void saveDatabaseMetadata_shouldUseDetectedContentType_whenClientTypeDiffers() {
        // given
        MockMultipartFile spoofedFile = new MockMultipartFile(
                "file",
                FAKER.file().fileName(null, null, "pdf", null),
                "text/html",
                FAKER.lorem().characters(10).getBytes());
        when(fileMetadataRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        // when
        FileMetadata result = fileMetadataService.saveDatabaseMetadata(
                spoofedFile, uniqueName, fileHash, DETECTED_TYPE, user);

        // then
        assertThat(result.getUniqueName()).isEqualTo(uniqueName);
        assertThat(result.getFileHash()).isEqualTo(fileHash);
        assertThat(result.getType()).isEqualTo(DETECTED_TYPE);
        assertThat(result.getScanStatus()).isEqualTo(ScanStatus.PENDING_SCAN);
    }

    @Test
    @DisplayName("saveFileWithOutboxEvent - отмечает загрузку и сохраняет метаданные с событием outbox")
    void saveFileWithOutboxEvent_shouldSaveMetadataAndEvent_whenUploadIsRecorded() {
        // given
        when(fileMetadataRepository.save(any())).thenReturn(fileMetadata);

        // when
        FileMetadata result = fileMetadataService.saveFileWithOutboxEvent(
                multipartFile, uniqueName, fileHash, DETECTED_TYPE, user);

        // then
        assertThat(result).isEqualTo(fileMetadata);
        verify(fileMetadataRepository).save(any());
        verify(fileUploadPermissionService).markFileUploaded(user.getId());
        verify(outboxService).saveFileUploadEvent(fileMetadata, user.getId());
    }

    @Test
    @DisplayName("deleteFileAndUpdateUserStatus - удаляет метаданные и сбрасывает статус загрузки владельца")
    void deleteFileAndUpdateUserStatus_shouldResetUploadStatus_whenFileIsDeleted() {
        // given
        when(fileMetadataRepository.deleteByUniqueName(uniqueName)).thenReturn(1);

        // when
        fileMetadataService.deleteFileAndUpdateUserStatus(fileMetadata);

        // then
        verify(fileMetadataRepository).deleteByUniqueName(uniqueName);
        verify(userService).updateUploadStatus(user, FileUploadStatus.NOT_UPLOADED);
    }

    @Test
    @DisplayName("deleteDatabaseMetadata - выбрасывает FileNotFoundException, если запись для удаления отсутствует")
    void deleteDatabaseMetadata_shouldThrowFileNotFoundException_whenNoMetadataIsDeleted() {
        // given
        when(fileMetadataRepository.deleteByUniqueName(uniqueName)).thenReturn(0);

        // when / then
        assertThatThrownBy(() -> fileMetadataService.deleteDatabaseMetadata(uniqueName))
                .isInstanceOf(FileNotFoundException.class);
    }

    @Test
    @DisplayName("updateScanStatus - сохраняет файл с новым статусом сканирования")
    void updateScanStatus_shouldSaveNewStatus_whenFileExists() {
        // given
        when(fileMetadataRepository.findByUniqueName(uniqueName)).thenReturn(Optional.of(fileMetadata));

        // when
        fileMetadataService.updateScanStatus(uniqueName, ScanStatus.CLEAN);

        // then
        assertThat(fileMetadata.getScanStatus()).isEqualTo(ScanStatus.CLEAN);
        verify(fileMetadataRepository).save(fileMetadata);
    }

    @Test
    @DisplayName("findByUniqueName - выбрасывает FileNotFoundException, если метаданные отсутствуют")
    void findByUniqueName_shouldThrowFileNotFoundException_whenFileIsMissing() {
        // given
        when(fileMetadataRepository.findByUniqueName(uniqueName)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> fileMetadataService.findByUniqueName(uniqueName))
                .isInstanceOf(FileNotFoundException.class);
    }
}
