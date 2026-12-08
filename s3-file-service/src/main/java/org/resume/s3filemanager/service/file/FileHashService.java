package org.resume.s3filemanager.service.file;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.DigestUtils;
import org.resume.s3filemanager.exception.DuplicateFileException;
import org.resume.s3filemanager.repository.FileMetadataRepository;
import org.springframework.stereotype.Service;

/**
 * Вычисляет MD5 файла и обнаруживает дубликаты в пределах одного пользователя.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileHashService {

    private final FileMetadataRepository fileMetadataRepository;

    /**
     * Возвращает MD5 содержимого файла в шестнадцатеричном формате.
     */
    public String calculateMD5(byte[] fileBytes) {
        return DigestUtils.md5DigestAsHex(fileBytes);
    }

    /**
     * Выбрасывает исключение, если у пользователя уже есть файл с таким хешем.
     *
     * @throws DuplicateFileException если найден дубликат
     */
    public void checkDuplicateInDatabase(String fileHash, Long userId) {
        if (fileMetadataRepository.existsByFileHashAndUserId(fileHash, userId)) {
            log.warn("Duplicate file detected with hash: {} for user: {}", fileHash, userId);
            throw new DuplicateFileException();
        }
    }
}
