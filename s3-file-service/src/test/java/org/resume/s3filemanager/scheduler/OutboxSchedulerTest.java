package org.resume.s3filemanager.scheduler;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.s3filemanager.service.kafka.OutboxService;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("OutboxScheduler - запуск обработки ожидающих outbox-событий")
class OutboxSchedulerTest {

    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private OutboxScheduler outboxScheduler;

    @Test
    @DisplayName("processOutboxEvents - запускает обработку ожидающих outbox-событий")
    void processOutboxEvents_shouldCallProcessPendingEvents_whenSchedulerTriggered() {
        // given / when
        outboxScheduler.processOutboxEvents();

        // then
        verify(outboxService).processPendingEvents();
    }
}
