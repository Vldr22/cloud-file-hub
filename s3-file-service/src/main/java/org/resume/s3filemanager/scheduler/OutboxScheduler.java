package org.resume.s3filemanager.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.resume.s3filemanager.service.kafka.OutboxService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Периодически передаёт ожидающие outbox-события в Kafka; ShedLock исключает параллельный запуск в кластере.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxScheduler {

    private static final String SHEDLOCK_NAME = "outbox-scheduler";

    private final OutboxService outboxService;

    /**
     * Запускает обработку ожидающих outbox-событий.
     */
    @Scheduled(fixedDelayString = "${app.outbox.scheduler-interval-ms}")
    @SchedulerLock(name = SHEDLOCK_NAME, lockAtMostFor = "${app.outbox.lock-at-most-for}")
    public void processOutboxEvents() {
        log.debug("Outbox scheduler triggered");
        outboxService.processPendingEvents();
    }
}
