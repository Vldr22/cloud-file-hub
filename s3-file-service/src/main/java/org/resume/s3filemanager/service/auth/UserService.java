package org.resume.s3filemanager.service.auth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.s3filemanager.constant.SecurityErrorMessages;
import org.resume.s3filemanager.entity.FileMetadata;
import org.resume.s3filemanager.entity.User;
import org.resume.s3filemanager.enums.FileUploadStatus;
import org.resume.s3filemanager.enums.UserRole;
import org.resume.s3filemanager.enums.UserStatus;
import org.resume.s3filemanager.exception.UserAlreadyExistsException;
import org.resume.s3filemanager.exception.UserNotFoundException;
import org.resume.s3filemanager.repository.FileMetadataRepository;
import org.resume.s3filemanager.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Создаёт пользователей и управляет их статусами и загрузками.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final FileMetadataRepository fileMetadataRepository;

    /**
     * Хеширует пароль и создаёт пользователя; уникальное ограничение БД закрывает гонку регистраций.
     *
     * @throws UserAlreadyExistsException если имя уже занято
     */
    public void createUser(String username, String password) {
        if (existsByUsername(username)) {
            throw new UserAlreadyExistsException();
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(UserRole.USER);
        user.setUploadStatus(FileUploadStatus.NOT_UPLOADED);

        try {
            userRepository.save(user);
        } catch (DataIntegrityViolationException e) {
            log.warn("Concurrent registration detected");
            throw new UserAlreadyExistsException();
        }
    }

    /**
     * Находит пользователя по имени.
     *
     * @throws UserNotFoundException если пользователь не найден
     */
    public User findByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> {
                    log.warn("User not found");
                    return new UserNotFoundException(username);
                });
    }

    /**
     * Находит пользователя для входа, скрывая факт отсутствия учётной записи.
     *
     * @throws BadCredentialsException если имя не найдено
     */
    public User findByUsernameForAuth(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new BadCredentialsException(SecurityErrorMessages.INVALID_CREDENTIALS));
    }

    /**
     * Проверяет, занято ли имя пользователя.
     */
    public boolean existsByUsername(String username) {
        return userRepository.existsByUsername(username);
    }

    /**
     * Обновляет статус загрузки, сохраняя выданный администратором {@code UNLIMITED}.
     */
    @Transactional
    public void updateUploadStatus(User user, FileUploadStatus status) {
        if (user.getUploadStatus() == FileUploadStatus.UNLIMITED) {
            log.debug("Upload status not changed: user has UNLIMITED upload status");
            return;
        }
        applyUploadStatus(user, status);
    }

    /**
     * Изменяет статус загрузки, включая административный режим {@code UNLIMITED}.
     */
    @Transactional
    public void overrideUploadStatus(User user, FileUploadStatus uploadStatus) {
        applyUploadStatus(user, uploadStatus);
    }

    /**
     * Возвращает страницу пользователей в порядке идентификатора.
     */
    public Page<User> findAll(Pageable pageable) {
        return userRepository.findAllByOrderByIdAsc(pageable);
    }

    /**
     * Находит пользователя по идентификатору.
     *
     * @throws UserNotFoundException если пользователь не найден
     */
    public User findById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
    }

    /**
     * Обновляет состояние учётной записи пользователя.
     */
    @Transactional
    public void updateStatus(User user, UserStatus status) {
        user.setStatus(status);
        userRepository.save(user);
    }

    private void applyUploadStatus(User user, FileUploadStatus uploadStatus) {
        user.setUploadStatus(uploadStatus);
        userRepository.save(user);
    }

    /**
     * Удаляет пользователя и его метаданные одной транзакцией.
     *
     * @return S3-ключи для очистки бакета после завершения транзакции
     */
    @Transactional
    public List<String> deleteWithFiles(User user) {
        List<FileMetadata> files = fileMetadataRepository.findAllByUserId(user.getId());
        fileMetadataRepository.deleteAll(files);
        userRepository.delete(user);

        return files.stream()
                .map(FileMetadata::getUniqueName)
                .toList();
    }
}
