package org.resume.s3filemanager.service.kafka;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.common.model.FileUploadEvent;
import org.resume.common.model.ScanStatus;
import org.resume.s3filemanager.entity.OutboxEvent;
import org.resume.s3filemanager.enums.OutboxStatus;
import org.resume.s3filemanager.exception.KafkaSendException;
import org.resume.s3filemanager.properties.OutboxProperties;
import org.resume.s3filemanager.repository.FileMetadataRepository;
import org.resume.s3filemanager.repository.OutboxRepository;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Отправляет одно outbox-событие и фиксирует результат обработки в отдельной транзакции.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(OutboxProperties.class)
public class OutboxEventProcessor {

    private final FileEventProducer fileEventProducer;
    private final ObjectMapper objectMapper;
    private final OutboxProperties outboxProperties;
    private final OutboxRepository outboxRepository;
    private final FileMetadataRepository fileMetadataRepository;

    /**
     * Помечает событие отправленным или планирует повтор с backoff.
     * После исчерпания попыток отправки Kafka переводит связанный файл в {@code ERROR}.
     */
    @Transactional(noRollbackFor = {KafkaSendException.class, JacksonException.class})
    public void process(OutboxEvent event) {
        try {
            FileUploadEvent fileUploadEvent = objectMapper.readValue(
                    event.getPayload(),
                    FileUploadEvent.class
            );

            fileEventProducer.sendFileUploadEvent(fileUploadEvent);

            event.setStatus(OutboxStatus.SENT);
            event.setSentAt(Instant.now());
            outboxRepository.save(event);

            log.info("Outbox event sent: id={}, fileId={}", event.getId(), fileUploadEvent.getFileId());

        } catch (KafkaSendException e) {
            handleFailedEvent(event, e);
            if (event.getStatus() == OutboxStatus.FAILED) {
                markFileScanError(e.getFileId());
            }
        } catch (JacksonException e) {
            handleFailedEvent(event, e);
        }
    }

    /**
     * Переводит файл в {@code ERROR}, чтобы администратор мог перезапустить сканирование.
     */
    private void markFileScanError(Long fileId) {
        fileMetadataRepository.findById(fileId).ifPresent(file -> {
            file.setScanStatus(ScanStatus.ERROR);
            log.warn("File marked as scan error after outbox failure: fileId={}", fileId);
        });
    }

    /**
     * Увеличивает число попыток и сохраняет следующий срок обработки или терминальный статус.
     */
    private void handleFailedEvent(OutboxEvent event, Exception e) {
        int newRetryCount = event.getRetryCount() + 1;
        event.setRetryCount(newRetryCount);

        if (newRetryCount > outboxProperties.getMaxRetryCount()) {
            event.setStatus(OutboxStatus.FAILED);
            log.error("Outbox event permanently failed after {} retries: id={}",
                    outboxProperties.getMaxRetryCount(), event.getId(), e);
        } else {
            long backoffMinutes = outboxProperties.getBaseBackoffMinutes() * (1L << newRetryCount);
            event.setNextRetryAt(Instant.now().plus(backoffMinutes, ChronoUnit.MINUTES));
            log.warn("Outbox event failed, retry {}/{} in {} minutes: id={}, cause={}",
                    newRetryCount, outboxProperties.getMaxRetryCount(), backoffMinutes, event.getId(), e.getMessage());
        }

        outboxRepository.save(event);
    }
}
