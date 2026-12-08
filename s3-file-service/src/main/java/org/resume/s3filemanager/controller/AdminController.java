package org.resume.s3filemanager.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.resume.common.model.ScanStatus;
import org.resume.s3filemanager.constant.ApiPaths;
import org.resume.s3filemanager.dto.*;
import org.resume.s3filemanager.enums.FileUploadStatus;
import org.resume.s3filemanager.enums.UserStatus;
import org.resume.s3filemanager.service.admin.AdminAuditService;
import org.resume.s3filemanager.service.admin.AdminFileService;
import org.resume.s3filemanager.service.admin.AdminUserService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Обрабатывает административные запросы к пользователям, файлам и журналу аудита.
 */
@RestController
@RequestMapping(ApiPaths.ADMIN)
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Администрирование пользователями, файлами и логами")
public class AdminController {

    private final AdminUserService adminUserService;
    private final AdminAuditService adminAuditService;
    private final AdminFileService adminFileService;

    /**
     * Возвращает страницу записей аудита по заданным фильтрам.
     */
    @Operation(summary = "Журнал аудита", description = "Возвращает логи с фильтрацией по пользователю, операции, статусу и дате")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Успешно"),
            @ApiResponse(responseCode = "400", description = "Начало периода позже конца"),
            @ApiResponse(responseCode = "401", description = "Токен отсутствует или истёк"),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав")
    })
    @Parameter(name = "page", description = "Номер страницы", example = "0")
    @Parameter(name = "size", description = "Размер страницы", example = "20")
    @GetMapping("/audit-logs")
    public CommonResponse<PageResponse<AuditLogResponse>> getAuditLogs(
            @Valid @ParameterObject AuditLogFilter filter,
            @Parameter(hidden = true) Pageable pageable) {
        return CommonResponse.success(PageResponse.from(adminAuditService.getAuditLogs(filter, pageable)));
    }

    /**
     * Возвращает страницу пользователей.
     */
    @Operation(summary = "Список пользователей", description = "Возвращает всех пользователей с пагинацией")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Успешно"),
            @ApiResponse(responseCode = "401", description = "Токен отсутствует или истёк"),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав")
    })
    @Parameter(name = "page", description = "Номер страницы", example = "0")
    @Parameter(name = "size", description = "Размер страницы", example = "20")
    @GetMapping("/users")
    public CommonResponse<PageResponse<UserDetailsResponse>> getUsers(@Parameter(hidden = true) Pageable pageable) {
        return CommonResponse.success(PageResponse.from(adminUserService.getUsers(pageable)));
    }

    /**
     * Изменяет статус пользователя.
     */
    @Operation(summary = "Изменить статус пользователя", description = "Меняет статус (ACTIVE/BLOCKED). При блокировке инвалидирует токен")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Статус изменён"),
            @ApiResponse(responseCode = "401", description = "Токен отсутствует или истёк"),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав"),
            @ApiResponse(responseCode = "404", description = "Пользователь не найден")
    })
    @PutMapping("/users/{userId}/status")
    public CommonResponse<UserDetailsResponse> changeUserStatus(
            @Parameter(description = "ID пользователя", example = "1") @PathVariable Long userId,
            @Parameter(description = "Новый статус", example = "BLOCKED") @RequestParam UserStatus status) {
        return CommonResponse.success(adminUserService.changeStatus(userId, status));
    }

    /**
     * Изменяет статус загрузки файлов пользователя.
     */
    @Operation(summary = "Изменить статус загрузки", description = "Меняет лимит загрузки файлов (UNLIMITED/NOT_UPLOADED/FILE_UPLOADED)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Статус изменён"),
            @ApiResponse(responseCode = "401", description = "Токен отсутствует или истёк"),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав"),
            @ApiResponse(responseCode = "404", description = "Пользователь не найден")
    })
    @PutMapping("/users/{userId}/file-upload-status")
    public CommonResponse<UserDetailsResponse> changeUserFileUploadStatus(
            @Parameter(description = "ID пользователя", example = "1") @PathVariable Long userId,
            @Parameter(description = "Новый статус загрузки", example = "UNLIMITED") @RequestParam FileUploadStatus uploadStatus) {
        return CommonResponse.success(adminUserService.changeFileUploadStatus(userId, uploadStatus));
    }

    /**
     * Удаляет пользователя и связанные с ним файлы.
     */
    @Operation(summary = "Удалить пользователя", description = "Удаляет пользователя вместе с его файлами (сначала БД, затем S3) и инвалидирует его токен")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Пользователь удалён"),
            @ApiResponse(responseCode = "401", description = "Токен отсутствует или истёк"),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав"),
            @ApiResponse(responseCode = "404", description = "Пользователь не найден")
    })
    @DeleteMapping("/users/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(
            @Parameter(description = "ID пользователя", example = "1") @PathVariable Long userId) {
        adminUserService.deleteUser(userId);
    }

    /**
     * Возвращает страницу файлов с указанным статусом сканирования.
     */
    @Operation(summary = "Файлы по статусу сканирования", description = "Возвращает файлы с указанным статусом (PENDING_SCAN/CLEAN/INFECTED/ERROR)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Успешно"),
            @ApiResponse(responseCode = "401", description = "Токен отсутствует или истёк"),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав")
    })
    @Parameter(name = "page", description = "Номер страницы", example = "0")
    @Parameter(name = "size", description = "Размер страницы", example = "20")
    @GetMapping("/files/scan-status")
    public CommonResponse<PageResponse<AdminFileResponse>> getFilesByScanStatus(
            @Parameter(description = "Статус сканирования", example = "CLEAN") @RequestParam ScanStatus scanStatus,
            @Parameter(hidden = true) Pageable pageable) {
        return CommonResponse.success(PageResponse.from(adminFileService.findAllByScanStatus(scanStatus, pageable)));
    }

    /**
     * Повторно отправляет на сканирование файл в статусе ERROR.
     */
    @Operation(summary = "Повторить сканирование файла", description = "Отправляет файл на повторное сканирование. Только для статуса ERROR")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Файл отправлен на сканирование"),
            @ApiResponse(responseCode = "400", description = "Файл не в статусе ERROR"),
            @ApiResponse(responseCode = "401", description = "Токен отсутствует или истёк"),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав"),
            @ApiResponse(responseCode = "404", description = "Файл не найден")
    })
    @PostMapping("/files/{fileId}/retry-scan")
    public CommonResponse<AdminFileResponse> retryScan(
            @Parameter(description = "ID файла", example = "1") @PathVariable Long fileId) {
        return CommonResponse.success(adminFileService.retryScan(fileId));
    }

    /**
     * Возвращает количество файлов по статусам сканирования.
     */
    @Operation(summary = "Статистика файлов", description = "Количество файлов по каждому статусу сканирования")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Успешно"),
            @ApiResponse(responseCode = "401", description = "Токен отсутствует или истёк"),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав")
    })
    @GetMapping("/files/stats")
    public CommonResponse<FileStatsResponse> getFileStats() {
        return CommonResponse.success(adminFileService.getFileStats());
    }

    /**
     * Удаляет файлы с указанным статусом сканирования.
     */
    @Operation(summary = "Удалить файлы по статусу", description = "Удаляет метаданные и объекты из S3 для всех файлов с указанным статусом сканирования")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Файлы удалены, в ответе количество удалённых записей"),
            @ApiResponse(responseCode = "401", description = "Токен отсутствует или истёк"),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав")
    })
    @DeleteMapping("/files/scan-status")
    public CommonResponse<Integer> deleteFilesByScanStatus(
            @Parameter(description = "Статус сканирования", example = "INFECTED") @RequestParam ScanStatus scanStatus) {
        return CommonResponse.success(adminFileService.deleteAllByScanStatus(scanStatus));
    }
}
