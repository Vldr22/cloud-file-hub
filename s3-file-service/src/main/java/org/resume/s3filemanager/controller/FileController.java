package org.resume.s3filemanager.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.resume.s3filemanager.constant.ApiPaths;
import org.resume.s3filemanager.dto.CommonResponse;
import org.resume.s3filemanager.dto.FileDownloadResponse;
import org.resume.s3filemanager.dto.FileResponse;
import org.resume.s3filemanager.dto.MultipleUploadResponse;
import org.resume.s3filemanager.security.AuthenticatedUser;
import org.resume.s3filemanager.service.file.FileFacadeService;
import org.resume.s3filemanager.validation.ValidBatchSize;
import org.resume.s3filemanager.validation.ValidFile;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Обрабатывает запросы загрузки, скачивания и удаления файлов.
 */
@Validated
@RestController
@RequestMapping(ApiPaths.FILES)
@RequiredArgsConstructor
@Tag(name = "Files", description = "Загрузка, скачивание и удаление файлов")
public class FileController {

    private final FileFacadeService fileFacadeService;

    /**
     * Загружает файл и запускает антивирусное сканирование.
     */
    @Operation(summary = "Загрузить файл", description = "Загружает один файл. Обычные пользователи — только 1 файл, админы — без ограничений")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Файл загружен и ожидает антивирусной проверки"),
            @ApiResponse(responseCode = "400", description = "Неверный тип или формат файла"),
            @ApiResponse(responseCode = "401", description = "Токен отсутствует или истёк"),
            @ApiResponse(responseCode = "403", description = "Лимит загрузки исчерпан или пользователь заблокирован"),
            @ApiResponse(responseCode = "409", description = "Файл уже существует"),
            @ApiResponse(responseCode = "413", description = "Файл превышает ${spring.servlet.multipart.max-file-size}")
    })
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CommonResponse<FileResponse> upload(
            @Parameter(description = "Файл для загрузки", required = true)
            @RequestParam("file") @ValidFile MultipartFile file,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        return CommonResponse.success(fileFacadeService.uploadFile(file, authenticatedUser));
    }

    /**
     * Загружает несколько файлов для администратора.
     */
    @Operation(summary = "Множественная загрузка",
            description = "Загружает до ${app.multiple-upload.max-batch-size} файлов. Только для администраторов")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Хотя бы один файл загружен успешно (частичный успех возможен)"),
            @ApiResponse(responseCode = "400", description = "Все файлы не прошли загрузку или превышен лимит файлов"),
            @ApiResponse(responseCode = "401", description = "Токен отсутствует или истёк"),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав")
    })
    @PostMapping(value = "/multiple-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CommonResponse<List<MultipleUploadResponse>> multipleUpload(
            @Parameter(description = "Файлы для загрузки (до ${app.multiple-upload.max-batch-size})", required = true)
            @RequestParam("files") @ValidBatchSize MultipartFile[] files,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        List<MultipleUploadResponse> results = fileFacadeService.multipleUpload(files, authenticatedUser);
        return CommonResponse.success(results);
    }

    /**
     * Возвращает содержимое файла, доступного для скачивания.
     */
    @Operation(summary = "Скачать файл", description = "Скачивает файл по уникальному имени")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Файл успешно скачан"),
            @ApiResponse(responseCode = "404", description = "Файл не найден"),
            @ApiResponse(responseCode = "409", description = "Файл не прошёл антивирусную проверку"),
            @ApiResponse(responseCode = "500", description = "Ошибка S3")
    })
    @SecurityRequirements
    @GetMapping("/{uniqueName}")
    public ResponseEntity<ByteArrayResource> download(
            @Parameter(description = "Уникальное имя файла", example = "212d7ce9-8451-4c4d-881e-d198593aa518.png")
            @PathVariable String uniqueName) {
        FileDownloadResponse response = fileFacadeService.downloadFile(uniqueName);
        ByteArrayResource resource = new ByteArrayResource(response.getContent());
        return ResponseEntity
                .ok()
                .contentLength(response.getSize())
                .header("Content-Type", response.getContentType())
                .header("Content-Disposition", "attachment; filename*=UTF-8''" + response.getFileName())
                .body(resource);
    }

    /**
     * Удаляет файл с учётом прав текущего пользователя.
     */
    @Operation(summary = "Удалить файл", description = "Удаляет файл по уникальному имени. Пользователи — только свои, админы — любые")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Файл удалён"),
            @ApiResponse(responseCode = "401", description = "Токен отсутствует или истёк"),
            @ApiResponse(responseCode = "403", description = "Нет прав на удаление чужого файла"),
            @ApiResponse(responseCode = "404", description = "Файл не найден")
    })
    @DeleteMapping("/{uniqueName}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @Parameter(description = "Уникальное имя файла", example = "212d7ce9-8451-4c4d-881e-d198593aa518.png")
            @PathVariable String uniqueName,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        fileFacadeService.deleteFile(uniqueName, authenticatedUser);
    }
}
