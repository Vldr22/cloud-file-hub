package org.resume.s3filemanager.service.validation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.s3filemanager.constant.ValidationMessages;
import org.resume.s3filemanager.enums.FileValidationErrorType;
import org.resume.s3filemanager.properties.UploadProperties;
import org.resume.s3filemanager.validation.FileValidationError;
import org.resume.s3filemanager.validation.FileValidator;
import org.resume.s3filemanager.validation.TikaFileDetector;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FileValidator - двухуровневая валидация файлов")
class FileValidatorTest {

    @Mock
    private TikaFileDetector tikaFileDetector;

    private FileValidator fileValidator;

    private MockMultipartFile validPdfFile;

    @BeforeEach
    void setUp() {
        fileValidator = new FileValidator(tikaFileDetector, new UploadProperties(DataSize.ofMegabytes(30)));
        validPdfFile = new MockMultipartFile(
                "file",
                "document.pdf",
                "application/pdf",
                new byte[]{1, 2, 3});
    }

    @Test
    @DisplayName("validateFile - отклоняет файл больше 30 МБ до чтения содержимого")
    void validateFile_shouldReturnSizeError_whenFileExceedsLimit() throws IOException {
        // given
        MultipartFile file = mock(MultipartFile.class);
        when(file.getSize()).thenReturn(DataSize.ofMegabytes(30).toBytes() + 1);

        // when
        Optional<FileValidationError> result = fileValidator.validateFile(file);

        // then
        assertThat(result).contains(new FileValidationError(
                FileValidationErrorType.SIZE_EXCEEDED, ValidationMessages.FILE_SIZE_EXCEEDED));
        verify(file, never()).getBytes();
        verifyNoInteractions(tikaFileDetector);
    }

    @Test
    @DisplayName("validateFile - допускает файл размером ровно 30 МБ")
    void validateFile_shouldAllowFile_whenSizeEqualsLimit() throws IOException {
        // given
        MultipartFile file = mock(MultipartFile.class);
        when(file.getSize()).thenReturn(DataSize.ofMegabytes(30).toBytes());
        when(file.getOriginalFilename()).thenReturn("document.pdf");
        when(file.getBytes()).thenReturn(validPdfFile.getBytes());
        when(tikaFileDetector.detectContentType(any(), eq("document.pdf"))).thenReturn("application/pdf");

        // when
        Optional<FileValidationError> result = fileValidator.validateFile(file);

        // then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("validateFile - возвращает FILE_EMPTY при отсутствии файла")
    void validateFile_shouldReturnFileEmpty_whenFileIsNull() {
        // given / when
        Optional<FileValidationError> result = fileValidator.validateFile(null);

        // then
        assertThat(result.map(FileValidationError::message)).contains(ValidationMessages.FILE_EMPTY);
        verifyNoInteractions(tikaFileDetector);
    }

    @Test
    @DisplayName("validateFile - возвращает FILE_EMPTY для файла без содержимого")
    void validateFile_shouldReturnFileEmpty_whenFileHasNoContent() {
        // given
        MockMultipartFile file = new MockMultipartFile("file", new byte[0]);

        // when
        Optional<FileValidationError> result = fileValidator.validateFile(file);

        // then
        assertThat(result.map(FileValidationError::message)).contains(ValidationMessages.FILE_EMPTY);
        verifyNoInteractions(tikaFileDetector);
    }

    @Test
    @DisplayName("validateFile - возвращает FILE_TYPE_UNKNOWN для пустого имени файла")
    void validateFile_shouldReturnTypeUnknown_whenFilenameIsBlank() {
        // given
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "",
                "application/pdf",
                new byte[]{1, 2, 3});

        // when
        Optional<FileValidationError> result = fileValidator.validateFile(file);

        // then
        assertThat(result.map(FileValidationError::message)).contains(ValidationMessages.FILE_TYPE_UNKNOWN);
    }

    @Test
    @DisplayName("validateFile - возвращает FILE_TYPE_UNKNOWN для имени без расширения")
    void validateFile_shouldReturnTypeUnknown_whenFileHasNoExtension() {
        // given
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "somefile",
                "application/pdf",
                new byte[]{1, 2, 3});

        // when
        Optional<FileValidationError> result = fileValidator.validateFile(file);

        // then
        assertThat(result.map(FileValidationError::message)).contains(ValidationMessages.FILE_TYPE_UNKNOWN);
    }

    @Test
    @DisplayName("validateFile - принимает PDF при общем Content-Type от клиента")
    void validateFile_shouldAcceptPdf_whenClientContentTypeIsGeneric() {
        // given
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "document.pdf",
                "application/octet-stream",
                new byte[]{1, 2, 3});

        when(tikaFileDetector.detectContentType(any(), eq("document.pdf"))).thenReturn("application/pdf");

        // when
        Optional<FileValidationError> result = fileValidator.validateFile(file);

        // then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("validateFile - отклоняет расширение exe до определения MIME-типа")
    void validateFile_shouldReportDisallowedExtension_whenExtensionIsExe() {
        // given
        var file = new MockMultipartFile(
                "file",
                "example.exe",
                "application/x-msdownload",
                new byte[]{1, 2, 3});

        // when
        Optional<FileValidationError> result = fileValidator.validateFile(file);

        // then
        assertThat(result.map(FileValidationError::message)).hasValueSatisfying(msg -> assertThat(msg).contains("exe"));
        verifyNoInteractions(tikaFileDetector);
    }

    @Test
    @DisplayName("validateFile - возвращает FILE_TYPE_UNKNOWN, если имя файла равно null")
    void validateFile_shouldReturnTypeUnknown_whenFilenameIsNull() {
        // given
        MockMultipartFile file = new MockMultipartFile(
                "file",
                null,
                "application/pdf",
                new byte[]{1, 2, 3});

        // when
        Optional<FileValidationError> result = fileValidator.validateFile(file);

        // then
        assertThat(result.map(FileValidationError::message)).contains(ValidationMessages.FILE_TYPE_UNKNOWN);
        verifyNoInteractions(tikaFileDetector);
    }

    @Test
    @DisplayName("validateFile - отклоняет файл с расширением PDF и определённым типом PNG")
    void validateFile_shouldReturnTypeNotAllowed_whenDetectedTypeDoesNotMatchExtension() {
        // given
        MockMultipartFile file = validPdfFile;

        when(tikaFileDetector.detectContentType(any(), eq("document.pdf"))).thenReturn("image/png");

        // when
        Optional<FileValidationError> result = fileValidator.validateFile(file);

        // then
        assertThat(result.map(FileValidationError::message)).contains(String.format(ValidationMessages.FILE_TYPE_NOT_ALLOWED, "pdf", "image/png"));
    }


    @Test
    @DisplayName("validateFile - принимает файл, если расширение и определённый MIME-тип совпадают")
    void validateFile_shouldReturnEmpty_whenFilePassesAllChecks() {
        // given
        MockMultipartFile file = validPdfFile;

        when(tikaFileDetector.detectContentType(any(), eq("document.pdf"))).thenReturn("application/pdf");

        // when
        Optional<FileValidationError> result = fileValidator.validateFile(file);

        // then
        assertThat(result).isEmpty();

        verify(tikaFileDetector).detectContentType(any(), eq("document.pdf"));
    }

    @Test
    @DisplayName("validateFile - возвращает FILE_PROCESSING_ERROR при ошибке чтения файла")
    void validateFile_shouldReturnProcessingError_whenReadingFileFails() throws Exception {
        // given
        MockMultipartFile file = mock(MockMultipartFile.class);

        when(file.isEmpty()).thenReturn(false);
        when(file.getOriginalFilename()).thenReturn("document.pdf");
        when(file.getBytes()).thenThrow(new IOException());

        // when
        Optional<FileValidationError> result = fileValidator.validateFile(file);

        // then
        assertThat(result.map(FileValidationError::message)).contains(ValidationMessages.FILE_PROCESSING_ERROR);
    }

    @Test
    @DisplayName("validateFile - возвращает FILE_PROCESSING_ERROR при ошибке определения MIME-типа")
    void validateFile_shouldReturnProcessingError_whenTypeDetectionFails() {
        // given
        MockMultipartFile file = validPdfFile;

        when(tikaFileDetector.detectContentType(any(), any()))
                .thenThrow(new RuntimeException());

        // when
        Optional<FileValidationError> result = fileValidator.validateFile(file);

        // then
        assertThat(result.map(FileValidationError::message)).contains(ValidationMessages.FILE_PROCESSING_ERROR);
    }
}
