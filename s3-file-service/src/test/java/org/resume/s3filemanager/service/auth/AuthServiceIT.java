package org.resume.s3filemanager.service.auth;

import com.github.javafaker.Faker;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.redisson.api.RedissonClient;
import org.resume.s3filemanager.BaseIntegrationTest;
import org.resume.s3filemanager.constant.SecurityConstants;
import org.resume.s3filemanager.dto.LoginRequest;
import org.resume.s3filemanager.dto.RegisterRequest;
import org.resume.s3filemanager.dto.UserDetailsResponse;
import org.resume.s3filemanager.entity.User;
import org.resume.s3filemanager.enums.FileUploadStatus;
import org.resume.s3filemanager.enums.UserRole;
import org.resume.s3filemanager.enums.UserStatus;
import org.resume.s3filemanager.exception.UserAlreadyExistsException;
import org.resume.s3filemanager.exception.UserBlockedException;
import org.resume.s3filemanager.repository.UserRepository;
import org.resume.s3filemanager.security.AuthenticatedUser;
import org.resume.s3filemanager.security.JwtCookieService;
import org.resume.s3filemanager.security.JwtWhitelistService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@DisplayName("AuthService - регистрация и аутентификация с PostgreSQL и Redis")
class AuthServiceIT extends BaseIntegrationTest {

    private static final Faker FAKER = new Faker();

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtWhitelistService jwtWhitelistService;

    @Autowired
    private RedissonClient redissonClient;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private JwtCookieService jwtCookieService;

    private String username;
    private String password;
    private HttpServletResponse response;

    @BeforeEach
    void setUp() {
        username = FAKER.name().username();
        password = FAKER.internet().password(8, 16);
        response = new MockHttpServletResponse();

        userRepository.deleteAll();
    }

    @Test
    @DisplayName("register - сохраняет пользователя с ролью USER и хешем пароля")
    void register_shouldPersistUser_whenUsernameIsAvailable() {
        // given
        RegisterRequest request = new RegisterRequest(username, password);

        // when
        authService.register(request);

        // then
        User saved = userRepository.findByUsername(username).orElseThrow();

        assertThat(saved.getUsername()).isEqualTo(username);
        assertThat(saved.getRole()).isEqualTo(UserRole.USER);
        assertThat(saved.getUploadStatus()).isEqualTo(FileUploadStatus.NOT_UPLOADED);
        assertThat(saved.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(passwordEncoder.matches(password, saved.getPassword())).isTrue();
    }

    @Test
    @DisplayName("register - отклоняет повторную регистрацию с тем же именем")
    void register_shouldRejectDuplicate_whenUsernameIsTaken() {
        // given
        RegisterRequest request = new RegisterRequest(username, password);
        authService.register(request);

        // when / then
        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(UserAlreadyExistsException.class);

        // then
        assertThat(userRepository.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("login - возвращает профиль и сохраняет токен в Redis")
    void login_shouldSaveTokenInRedis_whenCredentialsAreValid() {
        // given
        createActiveUser();
        LoginRequest request = new LoginRequest(username, password);

        // when
        UserDetailsResponse loginResponse = authService.login(request, response);

        // then
        String token = captureCookieToken(response);

        assertThat(loginResponse.username()).isEqualTo(username);
        assertThat(loginResponse.role()).isEqualTo(UserRole.USER);
        assertThat(token).isNotBlank();
        assertThat(jwtWhitelistService.isValid(username, token)).isTrue();
    }

    @Test
    @DisplayName("login - выбрасывает UserBlockedException при входе заблокированного пользователя")
    void login_shouldRejectBlockedUser_whenPasswordIsValid() {
        // given
        createBlockedUser();
        LoginRequest request = new LoginRequest(username, password);

        // when / then
        assertThatThrownBy(() -> authService.login(request, response))
                .isInstanceOf(UserBlockedException.class);

        // then
        assertThat(redissonClient.getBucket(SecurityConstants.JWT_PREFIX + username).isExists()).isFalse();
    }

    @Test
    @DisplayName("login - выбрасывает BadCredentialsException при неверном пароле")
    void login_shouldRejectCredentials_whenPasswordIsWrong() {
        // given
        createActiveUser();
        LoginRequest request = new LoginRequest(username, "wrong-password");

        // when / then
        assertThatThrownBy(() -> authService.login(request, response))
                .isInstanceOf(BadCredentialsException.class);

        // then
        assertThat(redissonClient.getBucket(SecurityConstants.JWT_PREFIX + username).isExists()).isFalse();
    }

    @Test
    @DisplayName("logout - отзывает токен в Redis и запрашивает очистку cookie")
    void logout_shouldRevokeTokenAndClearCookie_whenUserIsAuthenticated() {
        // given
        createActiveUser();
        authService.login(new LoginRequest(username, password), response);
        String token = captureCookieToken(response);

        // when
        authService.logout(new AuthenticatedUser(username, UserRole.USER), response);

        // then
        assertThat(jwtWhitelistService.isValid(username, token)).isFalse();

        verify(jwtCookieService).clearAuthCookie(response);
    }

    @Test
    @DisplayName("login - сохраняет действующий токен при повторном входе после выхода")
    void login_shouldSaveValidToken_whenUserLogsInAgainAfterLogout() {
        // given
        createActiveUser();
        LoginRequest request = new LoginRequest(username, password);

        // when
        authService.login(request, response);
        String firstToken = captureCookieToken(response);
        authService.logout(new AuthenticatedUser(username, UserRole.USER), response);

        // then
        assertThat(jwtWhitelistService.isValid(username, firstToken)).isFalse();

        HttpServletResponse secondResponse = new MockHttpServletResponse();

        // when
        authService.login(request, secondResponse);

        // then
        String secondToken = captureCookieToken(secondResponse);

        assertThat(jwtWhitelistService.isValid(username, secondToken)).isTrue();
    }

    // HELPERS
    private String captureCookieToken(HttpServletResponse response) {
        ArgumentCaptor<String> tokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(jwtCookieService).setAuthCookie(eq(response), tokenCaptor.capture());
        return tokenCaptor.getValue();
    }

    private void createActiveUser() {
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(UserRole.USER);
        user.setUploadStatus(FileUploadStatus.NOT_UPLOADED);
        user.setStatus(UserStatus.ACTIVE);
        userRepository.save(user);
    }

    private void createBlockedUser() {
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(UserRole.USER);
        user.setUploadStatus(FileUploadStatus.NOT_UPLOADED);
        user.setStatus(UserStatus.BLOCKED);
        userRepository.save(user);
    }
}
