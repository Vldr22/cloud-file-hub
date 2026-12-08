package org.resume.s3filemanager.service.file;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.common.model.FileScanResult;
import org.resume.common.model.ScanStatus;
import org.springframework.stereotype.Service;

/**
 * Применяет результаты антивирусной проверки и блокирует заражённые файлы.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileScanResultService {

    private final FileMetadataService fileMetadataService;
    private final YandexStorageService yandexStorageService;

    /**
     * Обновляет статус файла; заражённый объект блокируется в БД до удаления из S3.
     * Общей транзакции между БД и S3 нет, поэтому сбой удаления оставляет файл заблокированным.
     */
    public void processScanResult(FileScanResult result) {
        String s3Key = result.getS3Key();
        ScanStatus status = result.getStatus();

        if (status == ScanStatus.INFECTED) {
            handleInfectedFile(result);
        } else {
            fileMetadataService.updateScanStatus(s3Key, status);
        }
    }

    /**
     * Сначала блокирует заражённый файл в БД, затем удаляет объект из S3.
     */
    private void handleInfectedFile(FileScanResult result) {
        String s3Key = result.getS3Key();

        log.warn("Infected file detected: s3Key={}, virus={}",
                s3Key, result.getVirusName());

        fileMetadataService.updateScanStatus(s3Key, ScanStatus.INFECTED);

        try {
            yandexStorageService.deleteFileYandexS3(s3Key);
            log.debug("Infected file deleted from S3: s3Key={}", s3Key);

        } catch (Exception e) {
            log.error("Infected file blocked but S3 deletion failed, orphan object left: s3Key={}",
                    s3Key, e);
        }
    }
}
