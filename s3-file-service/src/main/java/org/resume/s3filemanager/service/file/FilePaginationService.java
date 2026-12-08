package org.resume.s3filemanager.service.file;

import lombok.RequiredArgsConstructor;
import org.resume.common.model.ScanStatus;
import org.resume.s3filemanager.dto.FileResponse;
import org.resume.s3filemanager.mapper.FileMapper;
import org.resume.s3filemanager.repository.FileMetadataRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * Возвращает постраничные списки файлов для публичного каталога и пользователя.
 */
@Service
@RequiredArgsConstructor
public class FilePaginationService {

    private final FileMetadataRepository fileMetadataRepository;
    private final FileMapper fileMapper;

    /**
     * Возвращает страницу файлов, прошедших проверку и доступных для скачивания.
     */
    public Page<FileResponse> paginate(Pageable pageable) {
        return fileMetadataRepository.findByScanStatusWithUser(ScanStatus.CLEAN, pageable)
                .map(fileMapper::toFileResponse);
    }

    /**
     * Возвращает страницу файлов пользователя независимо от статуса проверки.
     */
    public Page<FileResponse> findUserFiles(String username, Pageable pageable) {
        return fileMetadataRepository.findByUsernameWithUser(username, pageable)
                .map(fileMapper::toFileResponse);
    }
}
