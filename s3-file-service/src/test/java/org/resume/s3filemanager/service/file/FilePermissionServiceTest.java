package org.resume.s3filemanager.service.file;

import com.github.javafaker.Faker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.resume.s3filemanager.entity.FileMetadata;
import org.resume.s3filemanager.entity.User;
import org.resume.s3filemanager.enums.FileUploadStatus;
import org.resume.s3filemanager.enums.UserRole;
import org.resume.s3filemanager.exception.FileAccessDeniedException;
import org.resume.s3filemanager.exception.FileUploadLimitException;
import org.resume.s3filemanager.exception.UserNotFoundException;
import org.resume.s3filemanager.repository.UserRepository;
import org.resume.s3filemanager.security.AuthenticatedUser;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FilePermissionService - проверка прав на загрузку и удаление файлов")
class FilePermissionServiceTest {

    private static final Faker FAKER = new Faker();

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private FilePermissionService filePermissionService;

    private User user;
    private AuthenticatedUser authenticatedUser;

    @BeforeEach
    void setUp() {
        user = buildUser(UserRole.USER);
        user.setUploadStatus(FileUploadStatus.NOT_UPLOADED);
        authenticatedUser = new AuthenticatedUser(user.getUsername(), UserRole.USER);
    }

    @Test
    @DisplayName("checkUploadPermission - разрешает загрузку при статусе NOT_UPLOADED")
    void checkUploadPermission_shouldAllowUpload_whenStatusIsNotUploaded() {
        // given
        when(userRepository.findByUsername(user.getUsername())).thenReturn(Optional.of(user));

        // when
        User result = filePermissionService.checkUploadPermission(authenticatedUser);

        // then
        assertThat(result).isEqualTo(user);
    }

    @Test
    @DisplayName("checkUploadPermission - разрешает загрузку при статусе UNLIMITED")
    void checkUploadPermission_shouldAllowUpload_whenStatusIsUnlimited() {
        // given
        user.setUploadStatus(FileUploadStatus.UNLIMITED);
        when(userRepository.findByUsername(user.getUsername())).thenReturn(Optional.of(user));

        // when
        User result = filePermissionService.checkUploadPermission(authenticatedUser);

        // then
        assertThat(result).isEqualTo(user);
    }

    @Test
    @DisplayName("checkUploadPermission - выбрасывает FileUploadLimitException при статусе FILE_UPLOADED")
    void checkUploadPermission_shouldThrowFileUploadLimitException_whenStatusIsFileUploaded() {
        // given
        user.setUploadStatus(FileUploadStatus.FILE_UPLOADED);
        when(userRepository.findByUsername(user.getUsername())).thenReturn(Optional.of(user));

        // when / then
        assertThatThrownBy(() -> filePermissionService.checkUploadPermission(authenticatedUser))
                .isInstanceOf(FileUploadLimitException.class);
    }

    @Test
    @DisplayName("checkUploadPermission - выбрасывает UserNotFoundException, если пользователь отсутствует")
    void checkUploadPermission_shouldThrowUserNotFoundException_whenUserIsMissing() {
        // given
        when(userRepository.findByUsername(user.getUsername())).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> filePermissionService.checkUploadPermission(authenticatedUser))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    @DisplayName("checkDeletePermission - разрешает владельцу удалить свой файл без запроса в репозиторий")
    void checkDeletePermission_shouldAllowDeletion_whenUserIsOwner() {
        // given
        FileMetadata file = buildFileMetadata(user);

        // when
        filePermissionService.checkDeletePermission(authenticatedUser, file);

        // then
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("checkDeletePermission - разрешает администратору удалить чужой файл")
    void checkDeletePermission_shouldAllowDeletion_whenAdminDoesNotOwnFile() {
        // given
        AuthenticatedUser admin = new AuthenticatedUser(FAKER.name().username(), UserRole.ADMIN);
        FileMetadata file = buildFileMetadata(buildUser(UserRole.USER));

        // when
        filePermissionService.checkDeletePermission(admin, file);

        // then
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("checkDeletePermission - выбрасывает FileAccessDeniedException при попытке пользователя удалить чужой файл")
    void checkDeletePermission_shouldThrowFileAccessDeniedException_whenUserDoesNotOwnFile() {
        // given
        FileMetadata file = buildFileMetadata(buildUser(UserRole.USER));

        // when / then
        assertThatThrownBy(() -> filePermissionService.checkDeletePermission(authenticatedUser, file))
                .isInstanceOf(FileAccessDeniedException.class);
    }

    @Test
    @DisplayName("checkDeletePermission - разрешает администратору удалить свой файл")
    void checkDeletePermission_shouldAllowDeletion_whenAdminOwnsFile() {
        // given
        User adminUser = buildUser(UserRole.ADMIN);
        AuthenticatedUser admin = new AuthenticatedUser(adminUser.getUsername(), UserRole.ADMIN);
        FileMetadata file = buildFileMetadata(adminUser);

        // when
        filePermissionService.checkDeletePermission(admin, file);

        // then
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("markFileUploaded - переводит статус NOT_UPLOADED в FILE_UPLOADED")
    void markFileUploaded_shouldSetFileUploadedStatus_whenStatusIsNotUploaded() {
        // given
        when(userRepository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));

        // when
        filePermissionService.markFileUploaded(user.getId());

        // then
        assertThat(user.getUploadStatus()).isEqualTo(FileUploadStatus.FILE_UPLOADED);
    }

    @Test
    @DisplayName("markFileUploaded - оставляет статус UNLIMITED без сохранения пользователя")
    void markFileUploaded_shouldPreserveUnlimitedStatus_whenUserIsUnlimited() {
        // given
        user.setUploadStatus(FileUploadStatus.UNLIMITED);
        when(userRepository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));

        // when
        filePermissionService.markFileUploaded(user.getId());

        // then
        assertThat(user.getUploadStatus()).isEqualTo(FileUploadStatus.UNLIMITED);
        verify(userRepository, never()).save(any());
    }

    // === Helpers methods ===
    private User buildUser(UserRole role) {
        User owner = new User();
        owner.setId(FAKER.number().randomNumber());
        owner.setUsername(FAKER.name().username());
        owner.setRole(role);
        return owner;
    }

    private FileMetadata buildFileMetadata(User owner) {
        return FileMetadata.builder()
                .id(FAKER.number().randomNumber())
                .uniqueName(FAKER.internet().uuid())
                .originalName(FAKER.file().fileName())
                .fileHash(FAKER.crypto().md5())
                .size(FAKER.number().numberBetween(1024L, 10_000_000L))
                .user(owner)
                .build();
    }
}
