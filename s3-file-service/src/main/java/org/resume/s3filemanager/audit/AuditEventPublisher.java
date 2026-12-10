package org.resume.s3filemanager.audit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.s3filemanager.constant.MdcConstants;
import org.resume.s3filemanager.enums.CommonResponseStatus;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Создаёт события аудита с контекстом текущего запроса и публикует их.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditEventPublisher {

    private final ApplicationEventPublisher eventPublisher;

    /**
     * Публикует событие аудита с request ID и IP из MDC.
     */
    public void publish(String actorUsername,
                        AuditOperation operation,
                        ResourceType resourceType,
                        String resourceId,
                        CommonResponseStatus status,
                        String details) {
        try {
            String requestId = MDC.get(MdcConstants.REQUEST_ID);
            String ipAddress = MDC.get(MdcConstants.IP_ADDRESS);

            AuditEvent event = new AuditEvent(
                    requestId,
                    actorUsername,
                    ipAddress,
                    operation,
                    resourceType,
                    resourceId,
                    status,
                    details,
                    Instant.now()
            );

            eventPublisher.publishEvent(event);
            log.debug("Audit event published: {} {} - {}", operation, resourceType, status);

        } catch (Exception e) {
            log.error("Failed to publish audit event", e);
        }
    }
}
