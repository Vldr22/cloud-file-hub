package org.resume.s3filemanager.audit;

import org.resume.s3filemanager.enums.CommonResponseStatus;

import java.time.Instant;

/**
 * Содержит данные об аудируемой операции и контексте запроса.
 */
public record AuditEvent(
        String requestId,
        String username,
        String ipAddress,
        AuditOperation operation,
        ResourceType resourceType,
        String resourceId,
        CommonResponseStatus status,
        String details,
        Instant occurredAt
) {
}
