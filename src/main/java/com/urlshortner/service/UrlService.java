package com.urlshortner.service;

import com.urlshortner.dto.ShortenRequest;
import com.urlshortner.dto.ShortenResponse;
import com.urlshortner.dto.UrlStatsResponse;

public interface UrlService {

    /**
     * Shorten a URL. Performs deduplication — if the same originalUrl already exists
     * (and is not expired), returns the existing entry.
     *
     * @param request the shorten request DTO
     * @return the shorten response with short code and full short URL
     */
    ShortenResponse shorten(ShortenRequest request);

    /**
     * Resolve a short code to its original URL.
     * Implements cache-aside: Redis → PostgreSQL → populate cache.
     * Also increments click count and last-accessed time.
     *
     * @param shortCode the short code segment
     * @return the original URL
     * @throws com.urlshortner.exception.UrlNotFoundException if shortCode doesn't exist
     * @throws com.urlshortner.exception.UrlExpiredException  if the link has expired
     */
    String resolveShortCode(String shortCode);

    /**
     * Return analytics statistics for a given short code.
     *
     * @param shortCode the short code segment
     * @return stats DTO
     */
    UrlStatsResponse getStats(String shortCode);
}
