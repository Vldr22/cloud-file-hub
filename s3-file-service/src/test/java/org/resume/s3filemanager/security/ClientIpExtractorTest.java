package org.resume.s3filemanager.security;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("ClientIpExtractor - извлечение IP-адреса клиента из HTTP-запроса")
class ClientIpExtractorTest {

    private static final String IPV6_FULL = "0:0:0:0:0:0:0:1";

    @Test
    @DisplayName("extractClientIp - возвращает null при отсутствии запроса")
    void extractClientIp_shouldReturnNull_whenRequestIsNull() {
        // given / when
        String clientIp = ClientIpExtractor.extractClientIp(null);

        // then
        assertThat(clientIp).isNull();
    }

    @Test
    @DisplayName("extractClientIp - возвращает адрес соединения при наличии только X-Forwarded-For")
    void extractClientIp_shouldReturnRemoteAddr_whenOnlyXForwardedForIsPresent() {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "203.0.113.5, 10.0.0.1");
        request.setRemoteAddr("192.168.1.100");

        // when
        String clientIp = ClientIpExtractor.extractClientIp(request);

        // then
        assertThat(clientIp).isEqualTo("192.168.1.100");
    }

    @Test
    @DisplayName("extractClientIp - возвращает адрес из X-Real-IP")
    void extractClientIp_shouldReturnXRealIp_whenHeaderIsPresent() {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Real-IP", "203.0.113.10");

        // when
        String clientIp = ClientIpExtractor.extractClientIp(request);

        // then
        assertThat(clientIp).isEqualTo("203.0.113.10");
    }

    @Test
    @DisplayName("extractClientIp - преобразует полную запись IPv6-адреса loopback в 127.0.0.1")
    void extractClientIp_shouldNormalizeIpv6Loopback_whenAddressIsFullyExpanded() {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn(null);
        when(request.getHeader("X-Real-IP")).thenReturn(null);
        when(request.getRemoteAddr()).thenReturn(IPV6_FULL);

        // when
        String clientIp = ClientIpExtractor.extractClientIp(request);

        // then
        assertThat(clientIp).isEqualTo("127.0.0.1");
    }

    @Test
    @DisplayName("extractClientIp - преобразует сокращённую запись IPv6-адреса loopback в 127.0.0.1")
    void extractClientIp_shouldNormalizeIpv6Loopback_whenAddressIsCompressed() {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn(null);
        when(request.getHeader("X-Real-IP")).thenReturn(null);
        when(request.getRemoteAddr()).thenReturn("::1");

        // when
        String clientIp = ClientIpExtractor.extractClientIp(request);

        // then
        assertThat(clientIp).isEqualTo("127.0.0.1");
    }

    @Test
    @DisplayName("extractClientIp - возвращает адрес соединения при отсутствии IP-заголовков")
    void extractClientIp_shouldReturnRemoteAddr_whenIpHeadersAreAbsent() {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("192.168.1.100");

        // when
        String clientIp = ClientIpExtractor.extractClientIp(request);

        // then
        assertThat(clientIp).isEqualTo("192.168.1.100");
    }
}
