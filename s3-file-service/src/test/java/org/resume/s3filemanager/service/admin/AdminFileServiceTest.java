package org.resume.s3filemanager.service.admin;

import com.github.javafaker.Faker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.common.model.ScanStatus;
import org.resume.s3filemanager.dto.AdminFileResponse;
import org.resume.s3filemanager.dto.FileStatsResponse;
import org.resume.s3filemanager.entity.FileMetadata;
import org.resume.s3filemanager.entity.User;
import org.resume.s3filemanager.enums.UserRole;
import org.resume.s3filemanager.exception.FileNotFoundException;
import org.resume.s3filemanager.exception.InvalidScanStatusException;
import org.resume.s3filemanager.mapper.FileMapper;
import org.resume.s3filemanager.mapper.FileMapperImpl;
import org.resume.s3filemanager.repository.FileMetadataRepository;
import org.resume.s3filemanager.service.file.YandexStorageService;
import org.resume.s3filemanager.service.kafka.OutboxService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AdminFileService - административные операции с файлами")
class AdminFileServiceTest {

    private static final Faker FAKER = new Faker();

    @Mock
    private FileMetadataRepository fileMetadataRepository;

    @Mock
    private OutboxService outboxService;

    @Mock
    private YandexStorageService yandexStorageService;

    @Spy
    private FileMapper fileMapper = new FileMapperImpl();

    @InjectMocks
    private AdminFileService adminFileService;

    private FileMetadata fileMetadata;
    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(FAKER.number().randomNumber());
        user.setUsername(FAKER.name().username());
        user.setRole(UserRole.USER);

        fileMetadata = new FileMetadata();
        fileMetadata.setId(FAKER.number().randomNumber());
        fileMetadata.setUniqueName(FAKER.internet().uuid() + ".pdf");
        fileMetadata.setOriginalName(FAKER.file().fileName(null, null, "pdf", null));
        fileMetadata.setType("application/pdf");
        fileMetadata.setSize(FAKER.number().numberBetween(1L, 10_000_000L));
        fileMetadata.setScanStatus(ScanStatus.CLEAN);
        fileMetadata.setUser(user);
    }

    @Test
    @DisplayName("findAllByScanStatus - возвращает страницу файлов с указанным статусом сканирования")
    void findAllByScanStatus_shouldReturnFilePage_whenFilesMatchScanStatus() {
        // given
        Pageable pageable = PageRequest.of(0, 10);
        when(fileMetadataRepository.findByScanStatusWithUser(ScanStatus.CLEAN, pageable))
                .thenReturn(new PageImpl<>(List.of(fileMetadata)));

        // when
        Page<AdminFileResponse> result = adminFileService.findAllByScanStatus(ScanStatus.CLEAN, pageable);

        // then
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().uniqueName()).isEqualTo(fileMetadata.getUniqueName());
        assertThat(result.getContent().getFirst().scanStatus()).isEqualTo(ScanStatus.CLEAN);
        assertThat(result.getContent().getFirst().uploadedUserName()).isEqualTo(user.getUsername());
        verify(fileMetadataRepository).findByScanStatusWithUser(ScanStatus.CLEAN, pageable);
    }

    @Test
    @DisplayName("retryScan - переводит файл из ERROR в PENDING_SCAN, сбрасывает счётчик и сохраняет outbox-событие")
    void retryScan_shouldScheduleNewScan_whenFileStatusIsError() {
        // given
        fileMetadata.setScanStatus(ScanStatus.ERROR);
        fileMetadata.setRetryCount(4);
        when(fileMetadataRepository.findById(fileMetadata.getId()))
                .thenReturn(Optional.of(fileMetadata));

        // when
        AdminFileResponse result = adminFileService.retryScan(fileMetadata.getId());

        // then
        assertThat(result.scanStatus()).isEqualTo(ScanStatus.PENDING_SCAN);
        assertThat(fileMetadata.getRetryCount()).isZero();
        verify(fileMetadataRepository).save(fileMetadata);
        verify(outboxService).saveFileUploadEvent(fileMetadata, fileMetadata.getUser().getId());
    }

    @Test
    @DisplayName("retryScan - выбрасывает FileNotFoundException, если файл отсутствует")
    void retryScan_shouldThrowFileNotFoundException_whenFileIsMissing() {
        // given
        when(fileMetadataRepository.findById(fileMetadata.getId()))
                .thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> adminFileService.retryScan(fileMetadata.getId()))
                .isInstanceOf(FileNotFoundException.class);
    }

    @Test
    @DisplayName("retryScan - выбрасывает InvalidScanStatusException и пропускает запись события для статуса, отличного от ERROR")
    void retryScan_shouldThrowInvalidScanStatusException_whenFileStatusIsNotError() {
        // given
        fileMetadata.setScanStatus(ScanStatus.CLEAN);
        when(fileMetadataRepository.findById(fileMetadata.getId()))
                .thenReturn(Optional.of(fileMetadata));

        // when / then
        assertThatThrownBy(() -> adminFileService.retryScan(fileMetadata.getId()))
                .isInstanceOf(InvalidScanStatusException.class);

        verify(fileMetadataRepository, never()).save(any());
        verifyNoInteractions(outboxService);
    }

    @Test
    @DisplayName("getFileStats - возвращает количество файлов по статусам сканирования и общий итог")
    void getFileStats_shouldReturnCountsByScanStatus_whenRequested() {
        // given
        when(fileMetadataRepository.countByScanStatus(ScanStatus.PENDING_SCAN)).thenReturn(3L);
        when(fileMetadataRepository.countByScanStatus(ScanStatus.CLEAN)).thenReturn(10L);
        when(fileMetadataRepository.countByScanStatus(ScanStatus.INFECTED)).thenReturn(1L);
        when(fileMetadataRepository.countByScanStatus(ScanStatus.ERROR)).thenReturn(2L);
        when(fileMetadataRepository.count()).thenReturn(16L);

        // when
        FileStatsResponse result = adminFileService.getFileStats();

        // then
        assertThat(result.pending()).isEqualTo(3L);
        assertThat(result.clean()).isEqualTo(10L);
        assertThat(result.infected()).isEqualTo(1L);
        assertThat(result.error()).isEqualTo(2L);
        assertThat(result.total()).isEqualTo(16L);
    }

    @Test
    @DisplayName("deleteAllByScanStatus - удаляет метаданные перед удалением объектов из S3")
    void deleteAllByScanStatus_shouldDeleteMetadataBeforeS3Objects_whenFilesMatchScanStatus() {
        // given
        FileMetadata second = new FileMetadata();
        second.setUniqueName(FAKER.internet().uuid() + ".pdf");
        second.setUser(user);

        when(fileMetadataRepository.findAllByScanStatus(ScanStatus.ERROR))
                .thenReturn(List.of(fileMetadata, second));

        // when
        int deleted = adminFileService.deleteAllByScanStatus(ScanStatus.ERROR);

        // then
        assertThat(deleted).isEqualTo(2);
        InOrder inOrder = inOrder(fileMetadataRepository, yandexStorageService);
        inOrder.verify(fileMetadataRepository).deleteAll(List.of(fileMetadata, second));
        inOrder.verify(yandexStorageService).deleteFileYandexS3(fileMetadata.getUniqueName());
        inOrder.verify(yandexStorageService).deleteFileYandexS3(second.getUniqueName());
    }

    @Test
    @DisplayName("deleteAllByScanStatus - продолжает очистку S3 после сбоя удаления одного объекта")
    void deleteAllByScanStatus_shouldContinueStorageCleanup_whenS3DeletionFailsForOneFile() {
        // given
        FileMetadata second = new FileMetadata();
        second.setUniqueName(FAKER.internet().uuid() + ".pdf");
        second.setUser(user);

        when(fileMetadataRepository.findAllByScanStatus(ScanStatus.ERROR))
                .thenReturn(List.of(fileMetadata, second));
        doThrow(new RuntimeException()).when(yandexStorageService)
                .deleteFileYandexS3(fileMetadata.getUniqueName());

        // when
        int deleted = adminFileService.deleteAllByScanStatus(ScanStatus.ERROR);

        // then
        assertThat(deleted).isEqualTo(2);
        verify(yandexStorageService).deleteFileYandexS3(second.getUniqueName());
    }

    @Test
    @DisplayName("deleteAllByScanStatus - удаляет метаданные и объекты S3 для заражённых файлов")
    void deleteAllByScanStatus_shouldDeleteMetadataAndS3Objects_whenStatusIsInfected() {
        // given
        fileMetadata.setScanStatus(ScanStatus.INFECTED);
        when(fileMetadataRepository.findAllByScanStatus(ScanStatus.INFECTED))
                .thenReturn(List.of(fileMetadata));

        // when
        int deleted = adminFileService.deleteAllByScanStatus(ScanStatus.INFECTED);

        // then
        assertThat(deleted).isEqualTo(1);
        InOrder inOrder = inOrder(fileMetadataRepository, yandexStorageService);
        inOrder.verify(fileMetadataRepository).deleteAll(List.of(fileMetadata));
        inOrder.verify(yandexStorageService).deleteFileYandexS3(fileMetadata.getUniqueName());
    }
}
