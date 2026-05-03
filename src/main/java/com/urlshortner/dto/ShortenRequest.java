package com.urlshortner.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.URL;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShortenRequest {

    @NotBlank(message = "Original URL must not be blank")
    @URL(message = "Please provide a valid URL (including http:// or https://)")
    private String originalUrl;

    /**
     * Optional custom alias (alphanumeric + hyphens, 3–30 chars).
     * If provided, it becomes the short code.
     */
    @Pattern(
        regexp = "^[a-zA-Z0-9-_]{3,30}$",
        message = "Custom alias must be 3–30 alphanumeric characters (hyphens and underscores allowed)"
    )
    private String customAlias;

    /**
     * Optional expiry in days (must be positive if provided).
     * Falls back to the configured default when null.
     */
    @Positive(message = "Expiry days must be a positive number")
    private Integer expiresInDays;
}
