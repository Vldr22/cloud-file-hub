package org.resume.s3filemanager.service.file;


import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.common.model.ScanStatus;
import org.resume.s3filemanager.entity.FileMetadata;
import org.resume.s3filemanager.entity.User;
import org.resume.s3filemanager.enums.FileUploadStatus;
import org.resume.s3filemanager.exception.FileNotFoundException;
import org.resume.s3filemanager.repository.FileMetadataRepository;
import org.resume.s3filemanager.service.auth.UserService;
import org.resume.s3filemanager.service.kafka.OutboxService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Управляет метаданными файлов и согласует их с состоянием загрузки пользователя.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileMetadataService {

    private final FileMetadataRepository fileMetadataRepository;
    private final FilePermissionService fileUploadPermissionService;
    private final UserService userService;
    private final OutboxService outboxService;

    /**
     * Сохраняет метаданные нового файла со статусом {@code PENDING_SCAN}.
     */
    public FileMetadata saveDatabaseMetadata(MultipartFile file, String uniqueFileName, String fileHash,
                                             String contentType, User user) {
        FileMetadata metadata = FileMetadata.builder()
                .uniqueName(uniqueFileName)
                .originalName(file.getOriginalFilename())
                .type(contentType)
                .size(file.getSize())
                .fileHash(fileHash)
                .scanStatus(ScanStatus.PENDING_SCAN)
                .user(user)
                .build();

        return fileMetadataRepository.save(metadata);
    }

    /**
     * Удаляет метаданные и сбрасывает лимит загрузки пользователя, если статус не {@code UNLIMITED}.
     */
    @Transactional
    public void deleteFileAndUpdateUserStatus(FileMetadata file) {
        deleteDatabaseMetadata(file.getUniqueName());
        userService.updateUploadStatus(file.getUser(), FileUploadStatus.NOT_UPLOADED);
    }

    /**
     * Сохраняет метаданные, статус загрузки и outbox-событие в одной транзакции.
     * Это не позволяет записать файл без события на антивирусную проверку.
     */
    @Transactional
    public FileMetadata saveFileWithOutboxEvent(MultipartFile file, String uniqueFileName, String fileHash,
                                                String contentType, User user) {
        fileUploadPermissionService.markFileUploaded(user.getId());
        FileMetadata saved = saveDatabaseMetadata(file, uniqueFileName, fileHash, contentType, user);
        outboxService.saveFileUploadEvent(saved, user.getId());
        return saved;
    }

    /**
     * Удаляет метаданные по уникальному имени.
     *
     * @throws FileNotFoundException если запись не найдена
     */
    @Transactional
    public void deleteDatabaseMetadata(String uniqueFileName) {
        int deleted = fileMetadataRepository.deleteByUniqueName(uniqueFileName);
        if (deleted == 0) {
            log.warn("File metadata not found for deletion: {}", uniqueFileName);
            throw new FileNotFoundException(uniqueFileName);
        }
    }

    /**
     * Обновляет статус антивирусной проверки файла.
     */
    @Transactional
    public void updateScanStatus(String uniqueName, ScanStatus status) {
        FileMetadata file = findByUniqueName(uniqueName);
        file.setScanStatus(status);
        fileMetadataRepository.save(file);
    }

    /**
     * Находит метаданные по уникальному имени вместе с владельцем.
     *
     * @throws FileNotFoundException если файл не найден
     */
    public FileMetadata findByUniqueName(String uniqueFileName) {
        return fileMetadataRepository.findByUniqueName(uniqueFileName)
                .orElseThrow(() -> new FileNotFoundException(uniqueFileName));
    }
}
