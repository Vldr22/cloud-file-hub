package org.resume.s3filemanager.service.admin;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.common.model.ScanStatus;
import org.resume.s3filemanager.dto.AdminFileResponse;
import org.resume.s3filemanager.dto.FileStatsResponse;
import org.resume.s3filemanager.entity.FileMetadata;
import org.resume.s3filemanager.exception.FileNotFoundException;
import org.resume.s3filemanager.exception.InvalidScanStatusException;
import org.resume.s3filemanager.mapper.FileMapper;
import org.resume.s3filemanager.repository.FileMetadataRepository;
import org.resume.s3filemanager.service.file.YandexStorageService;
import org.resume.s3filemanager.service.kafka.OutboxService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Выполняет административные операции со статусами и файлами.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminFileService {

    private final FileMetadataRepository fileMetadataRepository;
    private final OutboxService outboxService;
    private final YandexStorageService yandexStorageService;
    private final FileMapper fileMapper;

    /**
     * Возвращает страницу файлов с указанным статусом сканирования.
     */
    public Page<AdminFileResponse> findAllByScanStatus(ScanStatus scanStatus, Pageable pageable) {
        return fileMetadataRepository.findByScanStatusWithUser(scanStatus, pageable)
                .map(fileMapper::toAdminFileResponse);
    }

    /**
     * Перезапускает сканирование файла в статусе {@code ERROR} и сбрасывает счётчик попыток.
     */
    @Transactional
    public AdminFileResponse retryScan(Long fileId) {
        FileMetadata file = fileMetadataRepository.findById(fileId)
                .orElseThrow(() -> new FileNotFoundException(fileId.toString()));

        if (file.getScanStatus() != ScanStatus.ERROR) {
            throw new InvalidScanStatusException(file.getScanStatus());
        }

        file.setScanStatus(ScanStatus.PENDING_SCAN);
        file.setRetryCount(0);
        fileMetadataRepository.save(file);

        outboxService.saveFileUploadEvent(file, file.getUser().getId());

        return fileMapper.toAdminFileResponse(file);
    }

    /**
     * Возвращает количество файлов по статусам сканирования.
     */
    public FileStatsResponse getFileStats() {
        return FileStatsResponse.builder()
                .pending(fileMetadataRepository.countByScanStatus(ScanStatus.PENDING_SCAN))
                .clean(fileMetadataRepository.countByScanStatus(ScanStatus.CLEAN))
                .infected(fileMetadataRepository.countByScanStatus(ScanStatus.INFECTED))
                .error(fileMetadataRepository.countByScanStatus(ScanStatus.ERROR))
                .total(fileMetadataRepository.count())
                .build();
    }

    /**
     * Удаляет метаданные и объекты S3 для файлов с указанным статусом.
     * Ошибка удаления одного объекта логируется и не останавливает очистку остальных.
     *
     * @return количество удалённых записей
     */
    public int deleteAllByScanStatus(ScanStatus scanStatus) {
        List<FileMetadata> files = fileMetadataRepository.findAllByScanStatus(scanStatus);

        fileMetadataRepository.deleteAll(files);
        deleteFromStorage(files);

        return files.size();
    }

    /**
     * Удаляет объекты S3 по одному и продолжает после ошибки отдельного объекта.
     */
    private void deleteFromStorage(List<FileMetadata> files) {
        for (FileMetadata file : files) {
            try {
                yandexStorageService.deleteFileYandexS3(file.getUniqueName());
            } catch (Exception e) {
                log.error("Metadata deleted but S3 cleanup failed, orphan object left: uniqueName={}",
                        file.getUniqueName(), e);
            }
        }
    }
}
