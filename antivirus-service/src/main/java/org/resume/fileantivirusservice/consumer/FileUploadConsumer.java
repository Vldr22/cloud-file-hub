package org.resume.fileantivirusservice.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.common.model.FileUploadEvent;
import org.resume.fileantivirusservice.config.KafkaRetryConfig;
import org.resume.fileantivirusservice.service.FileOrchestrationService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Принимает события загрузки файлов и передает их в процесс сканирования.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FileUploadConsumer {

    private final FileOrchestrationService fileOrchestrationService;

    /**
     * Ошибка обработки передается Spring Kafka для повторной доставки или отправки в DLT.
     */
    @KafkaListener(
            topics = "${kafka.topics.file-upload-events}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void consumeFileUploadEvent(FileUploadEvent event) {
        log.info("Received file upload event: fileId={}, s3Key={}, userId={}",
                event.getFileId(), event.getS3Key(), event.getUserId());

        fileOrchestrationService.processFileUpload(event);
    }
}
