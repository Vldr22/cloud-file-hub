package org.resume.s3filemanager.mapper;

import io.hypersistence.utils.hibernate.type.basic.Inet;
import org.mapstruct.Mapper;
import org.resume.s3filemanager.dto.AuditLogResponse;
import org.resume.s3filemanager.entity.AuditLog;

/**
 * Преобразует запись аудита в DTO ответа.
 */
@Mapper(config = MapStructConfig.class)
public interface AuditLogMapper {

    AuditLogResponse toAuditLogResponse(AuditLog auditLog);

    /**
     * Возвращает строковый IP-адрес или null, если адрес не задан.
     */
    default String toIpAddress(Inet inet) {
        if (inet == null) {
            return null;
        }
        return inet.getAddress();
    }
}
