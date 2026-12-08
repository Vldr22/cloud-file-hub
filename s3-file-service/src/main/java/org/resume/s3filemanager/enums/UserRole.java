package org.resume.s3filemanager.enums;

/**
 * Определяет роль пользователя при проверке доступа к API.
 */
public enum UserRole {
    ADMIN,
    USER;

    private static final String PREFIX = "ROLE_";

    /**
     * Возвращает authority в формате Spring Security.
     */
    public String getAuthority() {
        return PREFIX + name();
    }

    /**
     * Восстанавливает роль из authority со стандартным префиксом.
     */
    public static UserRole fromAuthority(String authority) {
        return valueOf(authority.substring(PREFIX.length()));
    }
}
