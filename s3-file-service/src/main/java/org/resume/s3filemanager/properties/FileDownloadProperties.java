package org.resume.s3filemanager.properties;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.time.Duration;

/**
 * Задаёт доступный клиентам адрес S3 и срок действия подписанных ссылок.
 */
@Validated
@Getter
@AllArgsConstructor
@ConfigurationProperties(prefix = "app.download")
public class FileDownloadProperties {

    @NotNull
    private final URI endpoint;

    @NotNull
    @DurationMin(seconds = 1)
    @DurationMax(days = 7)
    private final Duration linkTtl;
}
