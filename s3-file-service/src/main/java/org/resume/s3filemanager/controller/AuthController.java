package org.resume.s3filemanager.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.resume.s3filemanager.constant.ApiPaths;
import org.resume.s3filemanager.constant.SuccessMessages;
import org.resume.s3filemanager.dto.CommonResponse;
import org.resume.s3filemanager.dto.LoginRequest;
import org.resume.s3filemanager.dto.RegisterRequest;
import org.resume.s3filemanager.dto.UserDetailsResponse;
import org.resume.s3filemanager.security.AuthenticatedUser;
import org.resume.s3filemanager.service.auth.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Обрабатывает HTTP-запросы регистрации, входа и выхода пользователей.
 */
@RestController
@RequestMapping(ApiPaths.AUTH)
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Регистрация, вход и выход из системы")
public class AuthController {

    private final AuthService authService;

    /**
     * Аутентифицирует пользователя и устанавливает cookie с токеном.
     */
    @Operation(summary = "Войти в систему", description = "Проверяет данные и устанавливает JWT Token в cookie")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Успешный вход"),
            @ApiResponse(responseCode = "400", description = "Ошибка валидации"),
            @ApiResponse(responseCode = "401", description = "Неверные учётные данные")
    })
    @SecurityRequirements
    @PostMapping("/login")
    public CommonResponse<UserDetailsResponse> login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        return CommonResponse.success(authService.login(request, response));
    }

    /**
     * Создаёт учётную запись пользователя.
     */
    @Operation(summary = "Регистрация", description = "Создаёт нового пользователя с ролью USER")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Пользователь создан"),
            @ApiResponse(responseCode = "400", description = "Ошибка валидации"),
            @ApiResponse(responseCode = "409", description = "Пользователь с таким именем уже зарегистрирован")
    })
    @SecurityRequirements
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public CommonResponse<String> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return CommonResponse.success(SuccessMessages.REGISTRATION_SUCCESS);
    }

    /**
     * Завершает сессию пользователя и очищает cookie с токеном.
     */
    @Operation(summary = "Выйти из системы", description = "Удаляет токен из whitelist и очищает cookie")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Успешный выход"),
            @ApiResponse(responseCode = "401", description = "Токен отсутствует или истёк")
    })
    @PostMapping("/logout")
    public CommonResponse<String> logout(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            HttpServletResponse response) {
        authService.logout(authenticatedUser, response);
        return CommonResponse.success(SuccessMessages.LOGOUT_SUCCESS);
    }
}
