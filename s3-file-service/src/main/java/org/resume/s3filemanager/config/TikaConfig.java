package org.resume.s3filemanager.config;

import org.apache.tika.Tika;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Предоставляет Apache Tika для определения типа файла по содержимому.
 */
@Configuration
public class TikaConfig {

    /**
     * Создаёт экземпляр Tika для определения типа содержимого файла.
     */
    @Bean
    public Tika tika() {
        return new Tika();
    }
}
