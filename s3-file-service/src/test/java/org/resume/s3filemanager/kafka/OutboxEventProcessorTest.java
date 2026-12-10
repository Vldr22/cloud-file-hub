package org.resume.s3filemanager.kafka;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.github.javafaker.Faker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.common.model.FileUploadEvent;
import org.resume.common.model.ScanStatus;
import org.resume.s3filemanager.entity.FileMetadata;
import org.resume.s3filemanager.entity.OutboxEvent;
import org.resume.s3filemanager.enums.OutboxEventType;
import org.resume.s3filemanager.enums.OutboxStatus;
import org.resume.s3filemanager.exception.KafkaSendException;
import org.resume.s3filemanager.properties.OutboxProperties;
import org.resume.s3filemanager.repository.FileMetadataRepository;
import org.resume.s3filemanager.repository.OutboxRepository;
import org.resume.s3filemanager.service.kafka.FileEventProducer;
import org.resume.s3filemanager.service.kafka.OutboxEventProcessor;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OutboxEventProcessor - отправка outbox-событий и обработка ошибок")
class OutboxEventProcessorTest {

    private static final Faker FAKER = new Faker();
    private static final Long FILE_ID = 1L;

    @Mock
    private FileEventProducer fileEventProducer;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private OutboxProperties outboxProperties;

    @Mock
    private OutboxRepository outboxRepository;

    @Mock
    private FileMetadataRepository fileMetadataRepository;

    @InjectMocks
    private OutboxEventProcessor outboxEventProcessor;

    private OutboxEvent outboxEvent;
    private FileUploadEvent fileUploadEvent;

    @BeforeEach
    void setUp() {
        outboxEvent = new OutboxEvent(OutboxEventType.FILE_UPLOAD,
                "{\"fileId\":" + FAKER.number().randomNumber() + "}");

        fileUploadEvent = FileUploadEvent.builder()
                .fileId(FAKER.number().randomNumber())
                .userId(FAKER.number().randomNumber())
                .s3Key(FAKER.internet().uuid() + ".pdf")
                .bucketName(FAKER.internet().slug())
                .originalFileName(FAKER.file().fileName(null, null, "pdf", null))
                .build();
    }

    @Test
    @DisplayName("process - сохраняет статус SENT и время успешной отправки")
    void process_shouldMarkAsSent_whenKafkaSendSucceeds() throws JacksonException {
        // given
        when(objectMapper.readValue(any(String.class), eq(FileUploadEvent.class)))
                .thenReturn(fileUploadEvent);

        // when
        outboxEventProcessor.process(outboxEvent);

        // then
        assertThat(outboxEvent.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(outboxEvent.getSentAt()).isNotNull();
        assertThat(outboxEvent.getSentAt()).isBefore(Instant.now().plusSeconds(1));

        verify(fileEventProducer).sendFileUploadEvent(fileUploadEvent);
        verify(outboxRepository).save(outboxEvent);
    }

    @Test
    @DisplayName("process - увеличивает счётчик и планирует повтор при ошибке Kafka")
    void process_shouldIncrementRetryCount_whenKafkaSendFails() throws JacksonException {
        // given
        when(objectMapper.readValue(any(String.class), eq(FileUploadEvent.class)))
                .thenReturn(fileUploadEvent);
        doThrow(new KafkaSendException(new RuntimeException(), 1L))
                .when(fileEventProducer).sendFileUploadEvent(any());
        when(outboxProperties.getMaxRetryCount()).thenReturn(3);
        when(outboxProperties.getBaseBackoffMinutes()).thenReturn(5L);

        // when
        outboxEventProcessor.process(outboxEvent);

        // then
        assertThat(outboxEvent.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(outboxEvent.getRetryCount()).isEqualTo(1);
        assertThat(outboxEvent.getNextRetryAt()).isAfter(Instant.now());

        verify(outboxRepository).save(outboxEvent);
    }

    @Test
    @DisplayName("process - сохраняет FAILED и переводит файл в ERROR после исчерпания попыток")
    void process_shouldMarkAsFailed_whenAllRetriesAreExhausted() throws JacksonException {
        // given
        FileMetadata file = FileMetadata.builder().id(FILE_ID).build();
        outboxEvent.setRetryCount(3);
        when(objectMapper.readValue(any(String.class), eq(FileUploadEvent.class)))
                .thenReturn(fileUploadEvent);
        doThrow(new KafkaSendException(new RuntimeException(), FILE_ID))
                .when(fileEventProducer).sendFileUploadEvent(any());
        when(outboxProperties.getMaxRetryCount()).thenReturn(3);
        when(fileMetadataRepository.findById(FILE_ID)).thenReturn(Optional.of(file));

        // when
        outboxEventProcessor.process(outboxEvent);

        // then
        assertThat(outboxEvent.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(outboxEvent.getRetryCount()).isEqualTo(4);
        assertThat(file.getScanStatus()).isEqualTo(ScanStatus.ERROR);

        verify(outboxRepository).save(outboxEvent);
    }

    @Test
    @DisplayName("process - планирует последний повтор, когда счётчик достигает лимита")
    void process_shouldScheduleRetry_whenRetryCountEqualsMax() throws JacksonException {
        // given
        outboxEvent.setRetryCount(2);
        when(objectMapper.readValue(any(String.class), eq(FileUploadEvent.class)))
                .thenReturn(fileUploadEvent);
        doThrow(new KafkaSendException(new RuntimeException(), FILE_ID))
                .when(fileEventProducer).sendFileUploadEvent(any());
        when(outboxProperties.getMaxRetryCount()).thenReturn(3);
        when(outboxProperties.getBaseBackoffMinutes()).thenReturn(5L);

        // when
        outboxEventProcessor.process(outboxEvent);

        // then
        assertThat(outboxEvent.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(outboxEvent.getRetryCount()).isEqualTo(3);
        assertThat(outboxEvent.getNextRetryAt()).isAfter(Instant.now());

        verify(outboxRepository).save(outboxEvent);
        verifyNoInteractions(fileMetadataRepository);
    }

    @Test
    @DisplayName("process - сохраняет FAILED после исчерпания попыток, если файл уже удалён")
    void process_shouldMarkAsFailed_whenFileAlreadyDeleted() throws JacksonException {
        // given
        outboxEvent.setRetryCount(3);
        when(objectMapper.readValue(any(String.class), eq(FileUploadEvent.class)))
                .thenReturn(fileUploadEvent);
        doThrow(new KafkaSendException(new RuntimeException(), FILE_ID))
                .when(fileEventProducer).sendFileUploadEvent(any());
        when(outboxProperties.getMaxRetryCount()).thenReturn(3);
        when(fileMetadataRepository.findById(FILE_ID)).thenReturn(Optional.empty());

        // when
        outboxEventProcessor.process(outboxEvent);

        // then
        assertThat(outboxEvent.getStatus()).isEqualTo(OutboxStatus.FAILED);

        verify(outboxRepository).save(outboxEvent);
    }

    @Test
    @DisplayName("process - увеличивает счётчик и сохраняет PENDING при ошибке десериализации")
    void process_shouldIncrementRetryCount_whenDeserializationFails() throws JacksonException {
        // given
        when(objectMapper.readValue(any(String.class), eq(FileUploadEvent.class)))
                .thenThrow(new JacksonException("error") {
                });
        when(outboxProperties.getMaxRetryCount()).thenReturn(3);
        when(outboxProperties.getBaseBackoffMinutes()).thenReturn(5L);

        // when
        outboxEventProcessor.process(outboxEvent);

        // then
        assertThat(outboxEvent.getRetryCount()).isEqualTo(1);
        assertThat(outboxEvent.getStatus()).isEqualTo(OutboxStatus.PENDING);

        verifyNoInteractions(fileEventProducer);
        verify(outboxRepository).save(outboxEvent);
    }

    @Test
    @DisplayName("process - назначает первый повтор с задержкой больше девяти минут при базовой задержке пять минут")
    void process_shouldScheduleFirstRetryWithBackoff_whenKafkaSendFails() throws JacksonException {
        // given
        when(objectMapper.readValue(any(String.class), eq(FileUploadEvent.class)))
                .thenReturn(fileUploadEvent);
        doThrow(new KafkaSendException(new RuntimeException(), 1L))
                .when(fileEventProducer).sendFileUploadEvent(any());
        when(outboxProperties.getMaxRetryCount()).thenReturn(3);
        when(outboxProperties.getBaseBackoffMinutes()).thenReturn(5L);

        // when
        outboxEventProcessor.process(outboxEvent);
        Instant nextRetryAfterFirst = outboxEvent.getNextRetryAt();

        // then
        assertThat(nextRetryAfterFirst).isAfter(Instant.now().plusSeconds(9 * 60));

        verify(outboxRepository).save(outboxEvent);
    }
}
