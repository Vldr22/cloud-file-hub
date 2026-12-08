package org.resume.common.model;

/**
 * Состояние файла, полученное в ходе антивирусной проверки.
 */
public enum ScanStatus {
    PENDING_SCAN,
    CLEAN,
    INFECTED,
    ERROR
}
