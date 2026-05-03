package com.urlshortner.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
@Getter
@Setter
public class AppProperties {

    /** Base URL used to construct the full short URL, e.g. http://localhost:8080 */
    private String baseUrl = "http://localhost:8080";

    /** Length of the auto-generated short code (Base62) */
    private int shortCodeLength = 6;

    /** Default expiry in days when none is provided by the client */
    private int defaultExpiryDays = 365;

    private Cache cache = new Cache();

    @Getter
    @Setter
    public static class Cache {
        /** TTL for short-URL cache entries in seconds */
        private long shortUrlTtlSeconds = 86400L;
    }
}
