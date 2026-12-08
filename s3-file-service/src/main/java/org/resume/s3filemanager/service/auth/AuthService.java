package org.resume.s3filemanager.service.auth;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.resume.s3filemanager.audit.AuditOperation;
import org.resume.s3filemanager.audit.Auditable;
import org.resume.s3filemanager.audit.ResourceType;
import org.resume.s3filemanager.constant.SecurityErrorMessages;
import org.resume.s3filemanager.dto.LoginRequest;
import org.resume.s3filemanager.dto.RegisterRequest;
import org.resume.s3filemanager.dto.UserDetailsResponse;
import org.resume.s3filemanager.entity.User;
import org.resume.s3filemanager.enums.UserStatus;
import org.resume.s3filemanager.exception.UserAlreadyExistsException;
import org.resume.s3filemanager.exception.UserBlockedException;
import org.resume.s3filemanager.exception.UserNotFoundException;
import org.resume.s3filemanager.mapper.UserMapper;
import org.resume.s3filemanager.security.JwtWhitelistService;
import org.resume.s3filemanager.security.JwtCookieService;
import org.resume.s3filemanager.security.JwtTokenService;
import org.resume.s3filemanager.security.AuthenticatedUser;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Содержит сценарии входа, регистрации, выхода и чтения профиля пользователя.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final JwtWhitelistService jwtWhitelistService;
    private final JwtCookieService jwtCookieService;
    private final UserService userService;
    private final UserMapper userMapper;

    /**
     * Проверяет учётные данные, сохраняет JWT в whitelist и устанавливает cookie.
     *
     * @throws UserNotFoundException если пользователь не найден
     * @throws UserBlockedException если учётная запись заблокирована
     * @throws BadCredentialsException если пароль неверен
     */
    public UserDetailsResponse login(LoginRequest request, HttpServletResponse response) {
        User user = verifyCredentials(request.username(), request.password());

        String token = jwtTokenService.generateToken(user.getUsername(), user.getRole());

        jwtWhitelistService.saveToken(
                user.getUsername(),
                token,
                jwtTokenService.getExpirationSeconds()
        );

        jwtCookieService.setAuthCookie(response, token);

        log.info("User logged in successfully");
        return userMapper.toUserDetailsResponse(user);
    }

    /**
     * Возвращает профиль пользователя по имени.
     */
    public UserDetailsResponse getCurrentUser(String username) {
        return userMapper.toUserDetailsResponse(userService.findByUsername(username));
    }

    /**
     * Регистрирует пользователя и публикует событие аудита.
     *
     * @throws UserAlreadyExistsException если имя уже занято
     */
    @Auditable(operation = AuditOperation.REGISTER, resourceType = ResourceType.USER)
    public void register(RegisterRequest request) {
        userService.createUser(request.username(), request.password());
        log.info("User registered successfully");
    }

    /**
     * Удаляет JWT из whitelist и очищает cookie пользователя.
     */
    public void logout(AuthenticatedUser authenticatedUser, HttpServletResponse response) {
        String username = authenticatedUser.username();

        jwtWhitelistService.deleteToken(username);
        jwtCookieService.clearAuthCookie(response);

        log.info("User logged out successfully");
    }

    private User verifyCredentials(String username, String password) {
        User user = userService.findByUsernameForAuth(username);

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new BadCredentialsException(SecurityErrorMessages.INVALID_CREDENTIALS);
        }

        if (user.getStatus() == UserStatus.BLOCKED) {
            log.warn("Blocked user attempted login");
            throw new UserBlockedException(username);
        }
        return user;
    }
}
