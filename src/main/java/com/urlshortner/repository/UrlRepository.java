package com.urlshortner.repository;

import com.urlshortner.entity.UrlEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface UrlRepository extends JpaRepository<UrlEntity, Long> {

    /**
     * Find a URL entity by its short code.
     */
    Optional<UrlEntity> findByShortCode(String shortCode);

    /**
     * Find a URL entity by the original URL (for deduplication).
     */
    Optional<UrlEntity> findByOriginalUrl(String originalUrl);

    /**
     * Check whether a short code already exists.
     */
    boolean existsByShortCode(String shortCode);

    /**
     * Atomically increment click count and update last accessed time.
     */
    @Modifying
    @Query("""
        UPDATE UrlEntity u
        SET u.clickCount = u.clickCount + 1,
            u.lastAccessedAt = :accessedAt
        WHERE u.shortCode = :shortCode
        """)
    void incrementClickCount(@Param("shortCode") String shortCode,
                             @Param("accessedAt") LocalDateTime accessedAt);
}
