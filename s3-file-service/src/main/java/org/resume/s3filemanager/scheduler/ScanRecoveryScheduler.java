package org.resume.s3filemanager.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.resume.s3filemanager.service.file.ScanRecoveryService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Запускает восстановление зависших сканирований с блокировкой ShedLock в кластере.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScanRecoveryScheduler {

    private static final String SHEDLOCK_NAME = "scan-recovery-scheduler";

    private final ScanRecoveryService scanRecoveryService;

    /**
     * Запускает обработку файлов, зависших на антивирусном сканировании.
     */
    @Scheduled(fixedDelayString = "${app.scan-recovery.scheduler-interval-ms}")
    @SchedulerLock(name = SHEDLOCK_NAME, lockAtMostFor = "${app.scan-recovery.lock-at-most-for}")
    public void recoverStuckFiles() {
        log.debug("Scan recovery scheduler triggered");
        scanRecoveryService.recoverStuckFiles();
    }
}
