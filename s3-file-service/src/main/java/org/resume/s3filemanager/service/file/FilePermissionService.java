package org.resume.s3filemanager.service.file;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.s3filemanager.entity.FileMetadata;
import org.resume.s3filemanager.entity.User;
import org.resume.s3filemanager.enums.FileUploadStatus;
import org.resume.s3filemanager.enums.UserRole;
import org.resume.s3filemanager.exception.FileAccessDeniedException;
import org.resume.s3filemanager.exception.FileUploadLimitException;
import org.resume.s3filemanager.exception.UserNotFoundException;
import org.resume.s3filemanager.repository.UserRepository;
import org.resume.s3filemanager.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Проверяет лимиты загрузки и права пользователя на удаление файлов.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FilePermissionService {

    private final UserRepository userRepository;

    /**
     * Разрешает загрузку для {@code UNLIMITED} и ещё не использовавших лимит пользователей.
     *
     * @throws FileUploadLimitException если пользователь уже загрузил файл
     * @throws UserNotFoundException если пользователь не найден
     */
    public User checkUploadPermission(AuthenticatedUser authenticatedUser) {
        String username = authenticatedUser.username();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UserNotFoundException(username));

        if (user.getUploadStatus() == FileUploadStatus.UNLIMITED) {
            return user;
        }

        if (user.getUploadStatus() == FileUploadStatus.FILE_UPLOADED) {
            throw new FileUploadLimitException();
        }

        log.debug("Upload permission granted");
        return user;
    }

    /**
     * Разрешает удаление владельцу файла или администратору.
     *
     * @throws FileAccessDeniedException если пользователь не владеет файлом
     */
    public void checkDeletePermission(AuthenticatedUser authenticatedUser, FileMetadata file) {
        boolean isAdmin = authenticatedUser.role() == UserRole.ADMIN;
        boolean isOwner = file.getUser().getUsername().equals(authenticatedUser.username());

        if (!isAdmin && !isOwner) {
            throw new FileAccessDeniedException();
        }
    }
    /**
     * Атомарно занимает лимит загрузки под блокировкой строки пользователя.
     * Пользователи со статусом {@code UNLIMITED} не изменяются.
     */
    @Transactional
    public void markFileUploaded(Long userId) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new UserNotFoundException(userId.toString()));

        if (user.getUploadStatus() == FileUploadStatus.UNLIMITED) {
            return;
        }

        if (user.getUploadStatus() != FileUploadStatus.NOT_UPLOADED) {
            throw new FileUploadLimitException();
        }

        user.setUploadStatus(FileUploadStatus.FILE_UPLOADED);
    }
}
