package org.resume.fileantivirusservice.producer;

import org.apache.kafka.clients.producer.RecordMetadata;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.common.model.FileScanResult;
import org.resume.common.model.ScanStatus;
import org.resume.common.properties.KafkaProperties;
import org.resume.fileantivirusservice.constant.ErrorMessages;
import org.resume.fileantivirusservice.exception.TechnicalException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("FileScanResultProducer - публикация результатов сканирования в Kafka")
class FileScanResultProducerTest {

    private static final String TOPIC = "file-scan-results";
    private static final String FILE_KEY = "document.pdf";

    @Mock
    private KafkaTemplate<String, FileScanResult> kafkaTemplate;

    @Mock
    private SendResult<String, FileScanResult> sendResult;

    @Mock
    private RecordMetadata recordMetadata;

    @Captor
    private ArgumentCaptor<FileScanResult> resultCaptor;

    private FileScanResultProducer fileScanResultProducer;

    @BeforeEach
    void setUp() {
        KafkaProperties.KafkaTopics topics = new KafkaProperties.KafkaTopics();
        topics.setFileScanResults(TOPIC);
        KafkaProperties properties = new KafkaProperties();
        properties.setTopics(topics);
        fileScanResultProducer = new FileScanResultProducer(kafkaTemplate, properties);
    }

    @Test
    @DisplayName("sendScanResult - отправляет результат в настроенный топик с ключом S3")
    void sendScanResult_shouldPublishWithS3Key_whenKafkaAcknowledgesSend() {
        // given
        FileScanResult scanResult = FileScanResult.builder().s3Key(FILE_KEY).status(ScanStatus.CLEAN).build();
        when(kafkaTemplate.send(TOPIC, FILE_KEY, scanResult)).thenReturn(CompletableFuture.completedFuture(sendResult));
        when(sendResult.getRecordMetadata()).thenReturn(recordMetadata);

        // when
        fileScanResultProducer.sendScanResult(scanResult);

        // then
        verify(kafkaTemplate).send(TOPIC, FILE_KEY, scanResult);
    }

    @Test
    @DisplayName("sendScanResult - преобразует сбой отправки в TechnicalException")
    void sendScanResult_shouldThrowTechnicalException_whenKafkaSendFails() {
        // given
        FileScanResult scanResult = FileScanResult.builder().s3Key(FILE_KEY).status(ScanStatus.CLEAN).build();
        var sendFailure = new IllegalStateException("Kafka send failed");
        when(kafkaTemplate.send(TOPIC, FILE_KEY, scanResult)).thenReturn(CompletableFuture.failedFuture(sendFailure));

        // when / then
        assertThatThrownBy(() -> fileScanResultProducer.sendScanResult(scanResult))
                .isInstanceOf(TechnicalException.class)
                .hasMessage(ErrorMessages.KAFKA_SEND_FAILED)
                .hasRootCause(sendFailure);
    }

    @Test
    @DisplayName("sendErrorScanResult - публикует ERROR с ключом файла и сообщением")
    void sendErrorScanResult_shouldPublishErrorStatus_whenGivenKeyAndMessage() {
        // given
        String errorMessage = "Scan retries exhausted";
        when(kafkaTemplate.send(eq(TOPIC), eq(FILE_KEY), any(FileScanResult.class)))
                .thenReturn(CompletableFuture.completedFuture(sendResult));
        when(sendResult.getRecordMetadata()).thenReturn(recordMetadata);

        // when
        fileScanResultProducer.sendErrorScanResult(FILE_KEY, errorMessage);

        // then
        verify(kafkaTemplate).send(eq(TOPIC), eq(FILE_KEY), resultCaptor.capture());
        FileScanResult publishedResult = resultCaptor.getValue();
        assertThat(publishedResult.getS3Key()).isEqualTo(FILE_KEY);
        assertThat(publishedResult.getStatus()).isEqualTo(ScanStatus.ERROR);
        assertThat(publishedResult.getErrorMessage()).isEqualTo(errorMessage);
    }
}
