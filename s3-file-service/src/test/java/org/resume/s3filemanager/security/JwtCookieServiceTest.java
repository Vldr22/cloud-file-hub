package org.resume.s3filemanager.security;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.s3filemanager.constant.SecurityConstants;
import org.resume.s3filemanager.properties.SecurityProperties;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("JwtCookieService - установка, очистка и чтение cookie авторизации")
class JwtCookieServiceTest {

    private static final String TOKEN = "my.jwt.token";

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private SecurityProperties securityProperties;

    @InjectMocks
    private JwtCookieService jwtCookieService;


    @Test
    @DisplayName("setAuthCookie - устанавливает cookie с токеном, защитными атрибутами и сроком действия JWT")
    void setAuthCookie_shouldAddSetCookieHeader_whenTokenIsProvided() {
        // given
        when(securityProperties.isCookieSecure()).thenReturn(false);
        when(jwtTokenService.getExpirationSeconds()).thenReturn(3600L);

        MockHttpServletResponse response = new MockHttpServletResponse();

        // when
        jwtCookieService.setAuthCookie(response, TOKEN);

        // then
        String setCookie = response.getHeader("Set-Cookie");
        assertThat(setCookie)
                .contains(SecurityConstants.COOKIE_NAME + "=" + TOKEN)
                .contains("HttpOnly")
                .contains("SameSite=Strict")
                .contains("Path=/")
                .contains("Max-Age=3600");
    }

    @Test
    @DisplayName("clearAuthCookie - устанавливает Max-Age=0 для cookie авторизации")
    void clearAuthCookie_shouldSetMaxAgeToZero_whenClearingCookie() {
        // given
        when(securityProperties.isCookieSecure()).thenReturn(false);
        MockHttpServletResponse response = new MockHttpServletResponse();

        // when
        jwtCookieService.clearAuthCookie(response);

        // then
        assertThat(response.getHeader("Set-Cookie"))
                .contains(SecurityConstants.COOKIE_NAME + "=")
                .contains("Max-Age=0");
    }

    @Test
    @DisplayName("extractToken - возвращает null, если в запросе нет cookie")
    void extractToken_shouldReturnNull_whenNoCookiesArePresent() {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest();

        // when
        String token = jwtCookieService.extractToken(request);

        // then
        assertThat(token).isNull();
    }

    @Test
    @DisplayName("extractToken - возвращает токен из cookie авторизации")
    void extractToken_shouldReturnToken_whenAuthCookieIsPresent() {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie(SecurityConstants.COOKIE_NAME, TOKEN));

        // when
        String token = jwtCookieService.extractToken(request);

        // then
        assertThat(token).isEqualTo(TOKEN);
    }

    @Test
    @DisplayName("extractToken - выбирает cookie авторизации среди нескольких cookie")
    void extractToken_shouldReturnAuthToken_whenMultipleCookiesArePresent() {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(
                new Cookie("other_cookie", "other_value"),
                new Cookie(SecurityConstants.COOKIE_NAME, TOKEN)
        );

        // when
        String token = jwtCookieService.extractToken(request);

        // then
        assertThat(token).isEqualTo(TOKEN);
    }

    @Test
    @DisplayName("extractToken - возвращает null, если имя cookie не совпадает")
    void extractToken_shouldReturnNull_whenCookieNameDoesNotMatch() {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("wrong_name", TOKEN));

        // when
        String token = jwtCookieService.extractToken(request);

        // then
        assertThat(token).isNull();
    }
}
