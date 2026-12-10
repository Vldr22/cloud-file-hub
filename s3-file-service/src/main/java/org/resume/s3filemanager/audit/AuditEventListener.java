package org.resume.s3filemanager.audit;

import io.hypersistence.utils.hibernate.type.basic.Inet;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.s3filemanager.config.AsyncConfig;
import org.resume.s3filemanager.entity.AuditLog;
import org.resume.s3filemanager.repository.AuditLogRepository;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Асинхронно сохраняет события аудита в базу данных.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditEventListener {

    private final AuditLogRepository auditLogRepository;

    /**
     * Сохраняет событие аудита; ошибки записи логируются и не прерывают обработку запроса.
     */
    @Async(AsyncConfig.EXECUTOR_BEAN_NAME)
    @EventListener
    public void onAuditEvent(AuditEvent event) {
        try {
            AuditLog auditLog = AuditLog.builder()
                    .requestId(event.requestId())
                    .username(event.username())
                    .ipAddress(toInet(event.ipAddress()))
                    .operation(event.operation())
                    .resourceType(event.resourceType())
                    .resourceId(event.resourceId())
                    .status(event.status())
                    .details(event.details())
                    .timestamp(event.occurredAt())
                    .build();

            auditLogRepository.save(auditLog);

            log.info("Audit log saved: {} - {}", event.operation(), event.status());

        } catch (Exception e) {
            log.error("Failed to save audit log", e);
        }
    }

    private Inet toInet(String ipAddress) {
        if (!StringUtils.hasText(ipAddress)) {
            return null;
        }
        return new Inet(ipAddress);
    }

}
