package org.resume.s3filemanager.service.admin;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.s3filemanager.dto.UserDetailsResponse;
import org.resume.s3filemanager.entity.User;
import org.resume.s3filemanager.enums.FileUploadStatus;
import org.resume.s3filemanager.enums.UserStatus;
import org.resume.s3filemanager.mapper.UserMapper;
import org.resume.s3filemanager.security.JwtWhitelistService;
import org.resume.s3filemanager.service.auth.UserService;
import org.resume.s3filemanager.service.file.YandexStorageService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Управляет пользователями и их доступом в административных сценариях.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserService userService;
    private final JwtWhitelistService jwtWhitelistService;
    private final YandexStorageService yandexStorageService;
    private final UserMapper userMapper;

    /**
     * Возвращает страницу пользователей.
     */
    public Page<UserDetailsResponse> getUsers(Pageable pageable) {
        return userService.findAll(pageable)
                .map(userMapper::toUserDetailsResponse);
    }

    /**
     * Изменяет статус пользователя и удаляет его JWT из whitelist при блокировке.
     */
    public UserDetailsResponse changeStatus(Long userId, UserStatus status) {
        User user = userService.findById(userId);
        userService.updateStatus(user, status);

        if (status == UserStatus.BLOCKED) {
            jwtWhitelistService.deleteToken(user.getUsername());
        }

        return userMapper.toUserDetailsResponse(user);
    }

    /**
     * Изменяет разрешённый режим загрузки файлов пользователя.
     */
    public UserDetailsResponse changeFileUploadStatus(Long userId, FileUploadStatus uploadStatus) {
        User user = userService.findById(userId);
        userService.overrideUploadStatus(user, uploadStatus);
        return userMapper.toUserDetailsResponse(user);
    }

    /**
     * Инвалидирует JWT, удаляет пользователя и метаданные, затем очищает S3 вне транзакции.
     * При сбое очистки объект остаётся в бакете, но недоступен через API.
     */
    public void deleteUser(Long userId) {
        User user = userService.findById(userId);
        jwtWhitelistService.deleteToken(user.getUsername());

        List<String> s3Keys = userService.deleteWithFiles(user);
        s3Keys.forEach(this::deleteFromStorage);
    }

    private void deleteFromStorage(String uniqueName) {
        try {
            yandexStorageService.deleteFileYandexS3(uniqueName);
        } catch (Exception e) {
            log.error("User deleted but S3 cleanup failed, orphan object left: uniqueName={}", uniqueName, e);
        }
    }
}
