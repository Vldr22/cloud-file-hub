package org.resume.s3filemanager.audit;

import org.resume.s3filemanager.enums.CommonResponseStatus;

import java.time.Instant;

/**
 * Событие аудита операции.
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
