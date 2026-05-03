package com.urlshortner.service;

import com.urlshortner.config.AppProperties;
import com.urlshortner.dto.ShortenRequest;
import com.urlshortner.dto.ShortenResponse;
import com.urlshortner.dto.UrlStatsResponse;
import com.urlshortner.entity.UrlEntity;
import com.urlshortner.exception.CustomAliasAlreadyExistsException;
import com.urlshortner.exception.UrlExpiredException;
import com.urlshortner.exception.UrlNotFoundException;
import com.urlshortner.repository.UrlRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class UrlServiceImpl implements UrlService {

    private static final String CACHE_PREFIX = "url:";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UrlRepository urlRepository;
    private final Base62Service base62Service;
    private final RedisTemplate<String, String> redisTemplate;
    private final AppProperties appProperties;

    // ─────────────────────────────────────────────────────────────────────────────
    // PUBLIC API
    // ─────────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public ShortenResponse shorten(ShortenRequest request) {
        log.info("Shortening URL: {}", request.getOriginalUrl());

        // 1. Custom alias path
        if (StringUtils.hasText(request.getCustomAlias())) {
            return handleCustomAlias(request);
        }

        // 2a. Deduplication — same original URL without expiry → return existing
        Optional<UrlEntity> existing = urlRepository.findByOriginalUrl(request.getOriginalUrl());
        if (existing.isPresent()) {
            UrlEntity entity = existing.get();
            // Only reuse if not expired
            if (!entity.isExpired()) {
                log.debug("Returning existing short code '{}' for URL: {}", entity.getShortCode(), request.getOriginalUrl());
                return toShortenResponse(entity);
            }
        }

        // 2b. Generate a new short code
        String shortCode = generateUniqueShortCode();
        LocalDateTime expiresAt = resolveExpiry(request.getExpiresInDays());

        UrlEntity entity = UrlEntity.builder()
                .originalUrl(request.getOriginalUrl())
                .shortCode(shortCode)
                .expiresAt(expiresAt)
                .build();

        urlRepository.save(entity);
        log.info("Created short code '{}' for URL: {}", shortCode, request.getOriginalUrl());
        return toShortenResponse(entity);
    }

    @Override
    @Transactional
    public String resolveShortCode(String shortCode) {
        log.debug("Resolving short code: {}", shortCode);

        // 1. Check Redis cache first (cache-aside pattern)
        String cacheKey = CACHE_PREFIX + shortCode;
        String cachedUrl = redisTemplate.opsForValue().get(cacheKey);
        if (cachedUrl != null) {
            log.debug("Cache HIT for short code: {}", shortCode);

            // Bug fix: cache hit must still validate expiry against the DB record.
            // An expired URL should NOT be served even if Redis still has it.
            UrlEntity entity = urlRepository.findByShortCode(shortCode)
                    .orElseThrow(() -> new UrlNotFoundException(shortCode));
            if (entity.isExpired()) {
                // Evict stale cache entry and throw
                redisTemplate.delete(cacheKey);
                log.warn("Short code '{}' expired; evicted from cache", shortCode);
                throw new UrlExpiredException(shortCode);
            }

            // Update analytics
            urlRepository.incrementClickCount(shortCode, LocalDateTime.now());
            return cachedUrl;
        }

        // 2. Cache MISS → fetch from DB
        log.debug("Cache MISS for short code: {}", shortCode);
        UrlEntity entity = urlRepository.findByShortCode(shortCode)
                .orElseThrow(() -> new UrlNotFoundException(shortCode));

        // 3. Expiry check
        if (entity.isExpired()) {
            log.warn("Short code '{}' has expired", shortCode);
            throw new UrlExpiredException(shortCode);
        }

        // 4. Populate cache
        long ttl = appProperties.getCache().getShortUrlTtlSeconds();
        redisTemplate.opsForValue().set(cacheKey, entity.getOriginalUrl(), ttl, TimeUnit.SECONDS);
        log.debug("Cached short code '{}' with TTL {}s", shortCode, ttl);

        // 5. Increment analytics
        urlRepository.incrementClickCount(shortCode, LocalDateTime.now());

        return entity.getOriginalUrl();
    }

    @Override
    @Transactional(readOnly = true)
    public UrlStatsResponse getStats(String shortCode) {
        log.debug("Fetching stats for short code: {}", shortCode);

        UrlEntity entity = urlRepository.findByShortCode(shortCode)
                .orElseThrow(() -> new UrlNotFoundException(shortCode));

        return UrlStatsResponse.builder()
                .shortCode(entity.getShortCode())
                .shortUrl(buildShortUrl(entity.getShortCode()))
                .originalUrl(entity.getOriginalUrl())
                .clickCount(entity.getClickCount())
                .createdAt(entity.getCreatedAt())
                .lastAccessedAt(entity.getLastAccessedAt())
                .expiresAt(entity.getExpiresAt())
                .expired(entity.isExpired())
                .build();
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ─────────────────────────────────────────────────────────────────────────────

    /**
     * Handle the custom alias path: validate uniqueness, save, and return.
     */
    private ShortenResponse handleCustomAlias(ShortenRequest request) {
        String alias = request.getCustomAlias();
        if (urlRepository.existsByShortCode(alias)) {
            throw new CustomAliasAlreadyExistsException(alias);
        }

        LocalDateTime expiresAt = resolveExpiry(request.getExpiresInDays());

        UrlEntity entity = UrlEntity.builder()
                .originalUrl(request.getOriginalUrl())
                .shortCode(alias)
                .customAlias(alias)
                .expiresAt(expiresAt)
                .build();

        urlRepository.save(entity);
        log.info("Created custom alias '{}' for URL: {}", alias, request.getOriginalUrl());
        return toShortenResponse(entity);
    }

    /**
     * Generate a unique Base62 short code, retrying on collision.
     * Uses SecureRandom for a cryptographically strong random seed,
     * avoiding the poor distribution and predictability of nanoTime.
     */
    private String generateUniqueShortCode() {
        int codeLen = appProperties.getShortCodeLength();
        String code;
        int attempts = 0;
        do {
            if (attempts >= 10) {
                throw new IllegalStateException("Failed to generate a unique short code after 10 attempts");
            }
            // Use a positive random long as the seed
            long seed = SECURE_RANDOM.nextLong(Long.MAX_VALUE);
            String encoded = base62Service.encode(seed, codeLen);
            // Trim or pad to exactly codeLen characters
            code = encoded.length() >= codeLen
                    ? encoded.substring(encoded.length() - codeLen)
                    : encoded;
            attempts++;
        } while (urlRepository.existsByShortCode(code));
        return code;
    }

    /**
     * Resolve the expiry date from the request, or use the configured default.
     */
    private LocalDateTime resolveExpiry(Integer expiresInDays) {
        int days = (expiresInDays != null) ? expiresInDays : appProperties.getDefaultExpiryDays();
        return LocalDateTime.now().plusDays(days);
    }

    private String buildShortUrl(String shortCode) {
        return appProperties.getBaseUrl() + "/" + shortCode;
    }

    private ShortenResponse toShortenResponse(UrlEntity entity) {
        return ShortenResponse.builder()
                .shortCode(entity.getShortCode())
                .shortUrl(buildShortUrl(entity.getShortCode()))
                .originalUrl(entity.getOriginalUrl())
                .createdAt(entity.getCreatedAt())
                .expiresAt(entity.getExpiresAt())
                .build();
    }
}
