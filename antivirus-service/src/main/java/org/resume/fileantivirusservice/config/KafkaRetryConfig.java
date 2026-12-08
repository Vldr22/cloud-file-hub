package org.resume.fileantivirusservice.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.common.TopicPartition;
import org.resume.common.model.FileUploadEvent;
import org.resume.common.properties.KafkaProperties;
import org.resume.fileantivirusservice.constant.ErrorMessages;
import org.resume.fileantivirusservice.producer.FileScanResultProducer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

/**
 * Настраивает повторную обработку Kafka-событий и отправку неуспешных сообщений в DLT.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(KafkaProperties.class)
public class KafkaRetryConfig {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final KafkaProperties kafkaProperties;
    private final FileScanResultProducer fileScanResultProducer;

    @Bean
    public DefaultErrorHandler errorHandler() {
        ExponentialBackOffWithMaxRetries backOff = createBackOff();
        DeadLetterPublishingRecoverer recoverer = createRecoverer();

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(recoverer, backOff);
        configureRetryListener(errorHandler);

        return errorHandler;
    }

    /**
     * Создает стратегию повторов с экспоненциально растущей задержкой.
     */
    private ExponentialBackOffWithMaxRetries createBackOff() {
        KafkaProperties.RetryConfig retry = kafkaProperties.getRetry();

        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(
                retry.getMaxAttempts()
        );
        backOff.setInitialInterval(retry.getBackoffDelay());
        backOff.setMultiplier(retry.getMultiplier());
        backOff.setMaxInterval(retry.getMaxInterval());

        return backOff;
    }

    /**
     * Создает обработчик, сохраняющий partition исходного сообщения при отправке в DLT.
     */
    private DeadLetterPublishingRecoverer createRecoverer() {
        return new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, e) -> {
                    log.error("Sending to DLT after {} attempts: topic={}, key={}, error={}",
                            kafkaProperties.getRetry().getMaxAttempts(),
                            record.topic(),
                            record.key(),
                            e.getMessage());

                    sendErrorStatus(record.value());

                    return new TopicPartition(
                            kafkaProperties.getTopics().getFileUploadEventsDlt(),
                            record.partition()
                    );
                }
        );
    }

    /**
     * Отправляет результат со статусом ERROR перед переносом события в DLT.
     */
    private void sendErrorStatus(Object recordValue) {
        try {
            if (recordValue instanceof FileUploadEvent event) {
                fileScanResultProducer.sendErrorScanResult(
                        event.getS3Key(),
                        ErrorMessages.DLQ_SCAN_FAILED
                );
                log.info("Error status sent for file: s3Key={}", event.getS3Key());
            }
        } catch (Exception e) {
            log.error("Failed to send error status: {}", e.getMessage());
        }
    }

    /**
     * Настраивает логирование повторов; исчерпание попыток фиксирует обработчик DLT.
     */
    private void configureRetryListener(DefaultErrorHandler errorHandler) {
        int maxAttempts = kafkaProperties.getRetry().getMaxAttempts();

        errorHandler.setRetryListeners((record, ex, deliveryAttempt) -> {
            if (deliveryAttempt <= maxAttempts) {
                log.warn("Retry attempt {}/{}: topic={}, key={}, error={}",
                        deliveryAttempt,
                        maxAttempts,
                        record.topic(),
                        record.key(),
                        ex.getMessage());
            }
        });
    }

}
