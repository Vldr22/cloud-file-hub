package org.resume.s3filemanager.service.admin;

import com.github.javafaker.Faker;
import io.hypersistence.utils.hibernate.type.basic.Inet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.resume.s3filemanager.BaseIntegrationTest;
import org.resume.s3filemanager.audit.AuditOperation;
import org.resume.s3filemanager.dto.AuditLogFilter;
import org.resume.s3filemanager.dto.AuditLogResponse;
import org.resume.s3filemanager.entity.AuditLog;
import org.resume.s3filemanager.enums.CommonResponseStatus;
import org.resume.s3filemanager.repository.AuditLogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AdminAuditService - фильтрация журнала аудита")
class AdminAuditServiceIT extends BaseIntegrationTest {

    private static final Faker FAKER = new Faker();

    @Autowired
    private AdminAuditService adminAuditService;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private String username;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        username = FAKER.name().username();
    }

    private void saveLog(String username, AuditOperation operation,
                         CommonResponseStatus status, Instant timestamp) {
        auditLogRepository.save(AuditLog.builder()
                .username(username)
                .ipAddress(new Inet("127.0.0.1"))
                .operation(operation)
                .status(status)
                .timestamp(timestamp)
                .build());
    }

    @Test
    @DisplayName("getAuditLogs - возвращает только записи указанного пользователя")
    void getAuditLogs_shouldReturnMatchingLogs_whenFilteredByUsername() {
        // given
        saveLog(username, AuditOperation.FILE_UPLOAD, CommonResponseStatus.SUCCESS, Instant.now());
        saveLog(FAKER.name().username(), AuditOperation.FILE_UPLOAD, CommonResponseStatus.SUCCESS, Instant.now());

        AuditLogFilter filter = new AuditLogFilter(
                username,
                null,
                null,
                null,
                null);

        // when
        Page<AuditLogResponse> result = adminAuditService.getAuditLogs(filter, PageRequest.of(0, 10));

        // then
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).username()).isEqualTo(username);
    }

    @Test
    @DisplayName("getAuditLogs - возвращает только записи с указанной операцией")
    void getAuditLogs_shouldReturnMatchingLogs_whenFilteredByOperation() {
        // given
        saveLog(username, AuditOperation.FILE_UPLOAD, CommonResponseStatus.SUCCESS, Instant.now());
        saveLog(username, AuditOperation.FILE_DELETE, CommonResponseStatus.SUCCESS, Instant.now());

        AuditLogFilter filter = new AuditLogFilter(
                null,
                AuditOperation.FILE_UPLOAD,
                null,
                null,
                null);

        // when
        Page<AuditLogResponse> result = adminAuditService.getAuditLogs(filter, PageRequest.of(0, 10));

        // then
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).operation()).isEqualTo(AuditOperation.FILE_UPLOAD);
    }

    @Test
    @DisplayName("getAuditLogs - возвращает только записи с указанным статусом")
    void getAuditLogs_shouldReturnMatchingLogs_whenFilteredByStatus() {
        // given
        saveLog(username, AuditOperation.FILE_UPLOAD, CommonResponseStatus.SUCCESS, Instant.now());
        saveLog(username, AuditOperation.FILE_UPLOAD, CommonResponseStatus.ERROR, Instant.now());

        AuditLogFilter filter = new AuditLogFilter(
                null,
                null,
                CommonResponseStatus.ERROR,
                null,
                null);

        // when
        Page<AuditLogResponse> result = adminAuditService.getAuditLogs(filter, PageRequest.of(0, 10));

        // then
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).status()).isEqualTo(CommonResponseStatus.ERROR);
    }

    @Test
    @DisplayName("getAuditLogs - возвращает только записи за указанный период")
    void getAuditLogs_shouldReturnMatchingLogs_whenFilteredByTimeRange() {
        // given
        Instant past = Instant.now().minusSeconds(3600);
        Instant now = Instant.now();

        saveLog(username, AuditOperation.FILE_UPLOAD, CommonResponseStatus.SUCCESS, past);
        saveLog(username, AuditOperation.FILE_UPLOAD, CommonResponseStatus.SUCCESS, now);

        Instant from = past.minusSeconds(60);
        Instant to = past.plusSeconds(60);

        AuditLogFilter filter = new AuditLogFilter(
                null,
                null,
                null,
                from,
                to);

        // when
        Page<AuditLogResponse> result = adminAuditService.getAuditLogs(filter, PageRequest.of(0, 10));

        // then
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().getFirst().timestamp()).isBetween(from, to);
    }

    @Test
    @DisplayName("getAuditLogs - возвращает все записи при пустом фильтре")
    void getAuditLogs_shouldReturnAllLogs_whenFilterIsEmpty() {
        // given
        saveLog(username, AuditOperation.FILE_UPLOAD, CommonResponseStatus.SUCCESS, Instant.now());
        saveLog(username, AuditOperation.FILE_DELETE, CommonResponseStatus.ERROR, Instant.now());

        AuditLogFilter filter = new AuditLogFilter(
                null,
                null,
                null,
                null,
                null);

        // when
        Page<AuditLogResponse> result = adminAuditService.getAuditLogs(filter, PageRequest.of(0, 10));

        // then
        assertThat(result.getTotalElements()).isEqualTo(2);
    }
}
