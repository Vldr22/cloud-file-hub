package org.resume.s3filemanager.security;

import jakarta.servlet.http.HttpServletRequest;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;

/**
 * Извлекает IP-адрес клиента из HTTP-запроса.
 */
@Slf4j
@UtilityClass
public class ClientIpExtractor {

    /**
     * Доверяет только {@code X-Real-IP}, который перезаписывает Nginx; {@code X-Forwarded-For} игнорируется.
     *
     * @return IP-адрес клиента или {@code null}, если запрос отсутствует
     */
    public static String extractClientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }

        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isEmpty()) {
            return realIp;
        }

        String remoteAddr = request.getRemoteAddr();

        // Localhost normalization для единообразия
        if ("0:0:0:0:0:0:0:1".equals(remoteAddr) || "::1".equals(remoteAddr)) {
            return "127.0.0.1";
        }

        return remoteAddr;
    }
}
