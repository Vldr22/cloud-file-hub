package org.resume.s3filemanager.security;

import org.resume.s3filemanager.enums.UserRole;
import org.springframework.security.core.AuthenticatedPrincipal;

/**
 * Представляет аутентифицированного пользователя текущего запроса.
 */
public record AuthenticatedUser(
        String username,
        UserRole role
) implements AuthenticatedPrincipal {

    /**
     * Возвращает имя пользователя для Spring Security.
     */
    @Override
    public String getName() {
        return username;
    }

}
