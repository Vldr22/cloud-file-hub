package org.resume.s3filemanager.kafka;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.github.javafaker.Faker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.common.properties.YandexStorageProperties;
import org.resume.s3filemanager.entity.FileMetadata;
import org.resume.s3filemanager.entity.OutboxEvent;
import org.resume.s3filemanager.entity.User;
import org.resume.s3filemanager.enums.OutboxEventType;
import org.resume.s3filemanager.enums.OutboxStatus;
import org.resume.s3filemanager.exception.OutboxSerializationException;
import org.resume.s3filemanager.properties.OutboxProperties;
import org.resume.s3filemanager.repository.OutboxRepository;
import org.resume.s3filemanager.service.kafka.OutboxEventProcessor;
import org.resume.s3filemanager.service.kafka.OutboxService;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OutboxService - сохранение событий загрузки и передача событий на обработку")
class OutboxServiceTest {

    private static final Faker FAKER = new Faker();

    @Mock
    private OutboxRepository outboxRepository;

    @Mock
    private OutboxEventProcessor outboxEventProcessor;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private OutboxProperties outboxProperties;

    @Mock
    private YandexStorageProperties yandexStorageProperties;

    @InjectMocks
    private OutboxService outboxService;

    private FileMetadata fileMetadata;
    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(FAKER.number().randomNumber());
        user.setUsername(FAKER.name().username());

        fileMetadata = FileMetadata.builder()
                .id(FAKER.number().randomNumber())
                .uniqueName(FAKER.internet().uuid() + ".pdf")
                .originalName(FAKER.file().fileName(null, null, "pdf", null))
                .type("application/pdf")
                .size(FAKER.number().numberBetween(1L, 10_000_000L))
                .fileHash(FAKER.internet().uuid())
                .user(user)
                .build();
    }

    @Test
    @DisplayName("saveFileUploadEvent - сохраняет событие загрузки со статусом PENDING после сериализации")
    void saveFileUploadEvent_shouldSavePendingEvent_whenSerializationSucceeds() throws JacksonException {
        // given
        String payload = "{\"fileId\":1}";
        when(yandexStorageProperties.getBucketName()).thenReturn("test-bucket");
        when(objectMapper.writeValueAsString(any())).thenReturn(payload);

        // when
        outboxService.saveFileUploadEvent(fileMetadata, user.getId());

        // then
        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(captor.capture());

        OutboxEvent saved = captor.getValue();
        assertThat(saved.getEventType()).isEqualTo(OutboxEventType.FILE_UPLOAD);
        assertThat(saved.getPayload()).isEqualTo(payload);
        assertThat(saved.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(saved.getRetryCount()).isEqualTo(0);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getNextRetryAt()).isNotNull();
    }

    @Test
    @DisplayName("saveFileUploadEvent - выбрасывает OutboxSerializationException при ошибке сериализации")
    void saveFileUploadEvent_shouldThrowOutboxSerializationException_whenSerializationFails() throws JacksonException {
        // given
        when(yandexStorageProperties.getBucketName()).thenReturn("test-bucket");
        when(objectMapper.writeValueAsString(any())).thenThrow(new JacksonException("error") {});

        // when / then
        assertThatThrownBy(() -> outboxService.saveFileUploadEvent(fileMetadata, user.getId()))
                .isInstanceOf(OutboxSerializationException.class);

        verify(outboxRepository, never()).save(any());
    }

    @Test
    @DisplayName("processPendingEvents - пропускает обработку, если репозиторий вернул пустую пачку")
    void processPendingEvents_shouldSkipProcessing_whenNoPendingEventsFound() {
        // given
        when(outboxProperties.getBatchSize()).thenReturn(10);
        when(outboxRepository.findPendingEvents(eq(OutboxStatus.PENDING), any(Instant.class), any(PageRequest.class)))
                .thenReturn(List.of());

        // when
        outboxService.processPendingEvents();

        // then
        verifyNoInteractions(outboxEventProcessor);
    }

    @Test
    @DisplayName("processPendingEvents - передаёт каждое найденное событие обработчику")
    void processPendingEvents_shouldProcessEachEvent_whenPendingEventsFound() {
        // given
        OutboxEvent event1 = mock(OutboxEvent.class);
        OutboxEvent event2 = mock(OutboxEvent.class);

        when(outboxProperties.getBatchSize()).thenReturn(10);
        when(outboxRepository.findPendingEvents(eq(OutboxStatus.PENDING), any(Instant.class), any(PageRequest.class)))
                .thenReturn(List.of(event1, event2));

        // when
        outboxService.processPendingEvents();

        // then
        verify(outboxEventProcessor).process(event1);
        verify(outboxEventProcessor).process(event2);
    }

    @Test
    @DisplayName("processPendingEvents - запрашивает первую страницу с настроенным размером пачки")
    void processPendingEvents_shouldUseConfiguredBatchSize_whenFetchingEvents() {
        // given
        int batchSize = 5;
        when(outboxProperties.getBatchSize()).thenReturn(batchSize);
        when(outboxRepository.findPendingEvents(any(), any(), any())).thenReturn(List.of());

        // when
        outboxService.processPendingEvents();

        // then
        verify(outboxRepository).findPendingEvents(
                eq(OutboxStatus.PENDING),
                any(Instant.class),
                eq(PageRequest.of(0, batchSize))
        );
    }
}
