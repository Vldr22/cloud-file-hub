package org.resume.fileantivirusservice.constant;

import lombok.experimental.UtilityClass;

/**
 * Сообщения об ошибках сервиса антивирусной проверки.
 */
@UtilityClass
public class ErrorMessages {

    // === S3 Errors ===
    public static final String S3_SERVICE_UNAVAILABLE = "S3 service unavailable";
    public static final String S3_STREAM_CLOSE_FAILED = "Failed to close S3 file stream";

    // === ClamAV Errors ===
    public static final String CLAMAV_UNAVAILABLE = "ClamAV service unavailable";
    public static final String CLAMAV_UNKNOWN_RESULT = "Unknown scan result type";

    // === Kafka Errors ===
    public static final String KAFKA_SEND_FAILED = "Failed to send scan result to Kafka";

    // === DLQ Errors ===
    public static final String DLQ_SCAN_FAILED = "File scan failed after multiple retry attempts";
}
