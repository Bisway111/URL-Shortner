package com.urlshortner.controller;

import com.urlshortner.dto.ShortenRequest;
import com.urlshortner.dto.ShortenResponse;
import com.urlshortner.dto.UrlStatsResponse;
import com.urlshortner.service.UrlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Slf4j
@Tag(name = "URL Shortener", description = "Operations for shortening, redirecting, and inspecting URLs")
public class UrlController {

    private final UrlService urlService;

    // ─── POST /api/url/shorten ────────────────────────────────────────────────────

    @PostMapping("/api/url/shorten")
    @Operation(summary = "Shorten a URL",
               description = "Accepts a long URL and returns a short code. Supports custom aliases and optional expiry.")
    public ResponseEntity<ShortenResponse> shorten(@Valid @RequestBody ShortenRequest request) {
        log.info("POST /api/url/shorten - originalUrl={}", request.getOriginalUrl());
        ShortenResponse response = urlService.shorten(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // ─── GET /{shortCode} ─────────────────────────────────────────────────────────

    /**
     * Content-negotiated redirect endpoint:
     *
     * - Real browser navigation (Accept: text/html) → HTTP 302 redirect to the original URL.
     * - JavaScript fetch() / Swagger UI (Accept: application/json or * /*) → HTTP 200 with
     *   a JSON body containing the redirect URL, because browsers cannot read CORS headers
     *   on a 302 response that points to an external domain.
     *
     * Regex constraint prevents this wildcard from matching reserved paths like
     * /swagger-ui.html, /api-docs, /favicon.ico, etc.
     */
    @GetMapping(value = "/{shortCode:[a-zA-Z0-9_-]{3,30}}",
                produces = {MediaType.TEXT_HTML_VALUE, MediaType.APPLICATION_JSON_VALUE, MediaType.ALL_VALUE})
    @Operation(
        summary = "Redirect to original URL",
        description = """
            Resolves the short code and redirects to the original URL.

            **Browser usage** (paste in address bar): returns `302 Found` with a `Location` header — the browser follows it automatically.

            **Swagger UI / API clients**: returns `200 OK` with a JSON body `{ "redirectUrl": "..." }` because browsers block cross-origin 302 redirects via fetch(). Copy the `redirectUrl` and open it in a new tab.
            """
    )
    @ApiResponses({
        @ApiResponse(responseCode = "302", description = "Redirect — browser will follow Location header automatically"),
        @ApiResponse(responseCode = "200", description = "Redirect URL returned as JSON (for API/Swagger clients)",
                     content = @Content(mediaType = "application/json",
                                        schema = @Schema(example = "{\"redirectUrl\":\"https://www.google.com\",\"shortCode\":\"abc123\"}"))),
        @ApiResponse(responseCode = "404", description = "Short code not found"),
        @ApiResponse(responseCode = "410", description = "Short URL has expired")
    })
    public ResponseEntity<?> redirect(@PathVariable String shortCode,
                                      HttpServletRequest request) {
        log.info("GET /{} - resolving redirect", shortCode);
        String originalUrl = urlService.resolveShortCode(shortCode);

        String acceptHeader = request.getHeader("Accept");
        boolean wantsBrowserRedirect = acceptHeader != null
                && acceptHeader.contains("text/html")
                && !acceptHeader.contains("application/json");

        if (wantsBrowserRedirect) {
            // Real browser navigation — send a proper 302 redirect
            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(URI.create(originalUrl))
                    .build();
        }

        // Swagger UI / fetch() / API clients — return JSON so CORS is not an issue
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "shortCode", shortCode,
                        "redirectUrl", originalUrl,
                        "note", "Open redirectUrl in your browser to follow the redirect."
                ));
    }

    // ─── GET /api/url/{shortCode}/stats ──────────────────────────────────────────

    @GetMapping("/api/url/{shortCode}/stats")
    @Operation(summary = "Get URL analytics",
               description = "Returns click count, creation date, last accessed time, and expiry for the given short code.")
    public ResponseEntity<UrlStatsResponse> getStats(@PathVariable String shortCode) {
        log.info("GET /api/url/{}/stats", shortCode);
        return ResponseEntity.ok(urlService.getStats(shortCode));
    }
}
