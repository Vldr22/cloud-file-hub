package org.resume.s3filemanager.service.file;

import com.github.javafaker.Faker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.s3filemanager.exception.DuplicateFileException;
import org.resume.s3filemanager.repository.FileMetadataRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FileHashService - вычисление хеша и обнаружение дубликатов")
class FileHashServiceTest {

    private static final Faker FAKER = new Faker();
    private static final String HELLO_CONTENT = "hello";
    private static final String HELLO_MD5 = "5d41402abc4b2a76b9719d911017c592";

    @Mock
    private FileMetadataRepository fileMetadataRepository;

    @InjectMocks
    private FileHashService fileHashService;

    private Long userId;

    @BeforeEach
    void setUp() {
        userId = FAKER.number().randomNumber();
    }

    @Test
    @DisplayName("calculateMD5 - возвращает ожидаемый MD5 для известного содержимого")
    void calculateMD5_shouldReturnExpectedHash_whenContentIsKnown() {
        // given
        byte[] content = HELLO_CONTENT.getBytes();

        // when
        String hash = fileHashService.calculateMD5(content);

        // then
        assertThat(hash).isEqualTo(HELLO_MD5);
    }

    @Test
    @DisplayName("calculateMD5 - возвращает одинаковый хеш для одинакового содержимого")
    void calculateMD5_shouldReturnSameHash_whenContentIsIdentical() {
        // given
        byte[] content = FAKER.lorem().sentence().getBytes();

        // when
        String hash1 = fileHashService.calculateMD5(content);
        String hash2 = fileHashService.calculateMD5(content);

        // then
        assertThat(hash1).isEqualTo(hash2);
    }

    @Test
    @DisplayName("calculateMD5 - возвращает разные хеши для двух входных значений")
    void calculateMD5_shouldReturnDifferentHashes_whenContentDiffers() {
        // given
        byte[] content1 = FAKER.lorem().sentence().getBytes();
        byte[] content2 = FAKER.lorem().sentence().getBytes();

        // when
        String hash1 = fileHashService.calculateMD5(content1);
        String hash2 = fileHashService.calculateMD5(content2);

        // then
        assertThat(hash1).isNotEqualTo(hash2);
    }

    @Test
    @DisplayName("calculateMD5 - возвращает хеш из 32 шестнадцатеричных символов")
    void calculateMD5_shouldReturnHexHash_whenCalled() {
        // given
        byte[] content = FAKER.lorem().sentence().getBytes();

        // when
        String hash = fileHashService.calculateMD5(content);

        // then
        assertThat(hash).hasSize(32);
        assertThat(hash).containsPattern("[0-9a-f]+");
    }

    @Test
    @DisplayName("checkDuplicateInDatabase - завершает проверку, если у пользователя нет дубликата")
    void checkDuplicateInDatabase_shouldComplete_whenNoDuplicateExists() {
        // given
        String fileHash = FAKER.crypto().md5();
        when(fileMetadataRepository.existsByFileHashAndUserId(fileHash, userId)).thenReturn(false);

        // when
        fileHashService.checkDuplicateInDatabase(fileHash, userId);

        // then
        verify(fileMetadataRepository).existsByFileHashAndUserId(fileHash, userId);
    }

    @Test
    @DisplayName("checkDuplicateInDatabase - выбрасывает DuplicateFileException, если у пользователя уже есть файл с таким хешем")
    void checkDuplicateInDatabase_shouldThrowDuplicateFileException_whenHashAlreadyExists() {
        // given
        String fileHash = FAKER.crypto().md5();
        when(fileMetadataRepository.existsByFileHashAndUserId(fileHash, userId)).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> fileHashService.checkDuplicateInDatabase(fileHash, userId))
                .isInstanceOf(DuplicateFileException.class);

        verify(fileMetadataRepository).existsByFileHashAndUserId(fileHash, userId);
    }

    @Test
    @DisplayName("checkDuplicateInDatabase - проверяет один и тот же хеш отдельно для каждого пользователя")
    void checkDuplicateInDatabase_shouldCheckEachUserSeparately_whenHashIsShared() {
        // given
        String fileHash = FAKER.crypto().md5();
        Long anotherUserId = userId + 1;

        when(fileMetadataRepository.existsByFileHashAndUserId(fileHash, userId)).thenReturn(false);
        when(fileMetadataRepository.existsByFileHashAndUserId(fileHash, anotherUserId)).thenReturn(true);

        // when
        fileHashService.checkDuplicateInDatabase(fileHash, userId);

        // when / then
        assertThatThrownBy(() -> fileHashService.checkDuplicateInDatabase(fileHash, anotherUserId))
                .isInstanceOf(DuplicateFileException.class);
    }
}
