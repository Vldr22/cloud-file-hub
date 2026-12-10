package org.resume.s3filemanager.enums;

/**
 * Описывает состояние доставки события из outbox.
 */
public enum OutboxStatus {
    PENDING,
    SENT,
    FAILED
}
