package org.resume.s3filemanager.audit;

/**
 * Тип действия, зафиксированного в аудите.
 */
public enum AuditOperation {
    REGISTER,

    FILE_UPLOAD,
    FILE_DOWNLOAD,
    FILE_DELETE,
}
