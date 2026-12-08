package org.resume.s3filemanager.repository;

import jakarta.transaction.Transactional;
import org.resume.common.model.ScanStatus;
import org.resume.s3filemanager.entity.FileMetadata;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Предоставляет запросы к метаданным файлов для пользовательских и фоновых операций.
 */
@Repository
public interface FileMetadataRepository extends JpaRepository<FileMetadata, Long> {

    boolean existsByFileHashAndUserId(String fileHash, Long userId);

    /**
     * Загружает файл вместе с владельцем по уникальному имени.
     */
    @Query("SELECT f FROM FileMetadata f JOIN FETCH f.user WHERE f.uniqueName = :uniqueName")
    Optional<FileMetadata> findByUniqueName(@Param("uniqueName") String uniqueName);

    /**
     * Удаляет запись по уникальному имени и возвращает количество удалённых строк.
     */
    @Modifying
    @Transactional
    @Query("DELETE FROM FileMetadata f WHERE f.uniqueName = :uniqueName")
    int deleteByUniqueName(@Param("uniqueName") String uniqueName);

    /**
     * Возвращает страницу файлов со статусом и загруженными владельцами, начиная с последних.
     */
    @Query(value = "SELECT f FROM FileMetadata f JOIN FETCH f.user WHERE f.scanStatus = :scanStatus ORDER BY f.uploadedAt DESC",
            countQuery = "SELECT count(f) FROM FileMetadata f WHERE f.scanStatus = :scanStatus")
    Page<FileMetadata> findByScanStatusWithUser(@Param("scanStatus") ScanStatus scanStatus, Pageable pageable);

    /**
     * Возвращает страницу файлов пользователя вместе с владельцем, начиная с последних.
     */
    @Query(value = "SELECT f FROM FileMetadata f JOIN FETCH f.user WHERE f.user.username = :username ORDER BY f.uploadedAt DESC",
            countQuery = "SELECT count(f) FROM FileMetadata f WHERE f.user.username = :username")
    Page<FileMetadata> findByUsernameWithUser(@Param("username") String username, Pageable pageable);

    List<FileMetadata> findAllByScanStatus(ScanStatus scanStatus);

    List<FileMetadata> findAllByUserId(Long userId);

    /**
     * Выбирает ограниченную страницу файлов заданного статуса, загруженных до указанного времени.
     */
    List<FileMetadata> findByScanStatusAndUploadedAtBefore(ScanStatus scanStatus, Instant cutoff, Pageable pageable);

    long countByScanStatus(ScanStatus scanStatus);
}
