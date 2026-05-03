# URL Shortener 🔗

A production-ready URL Shortener built with **Java 17**, **Spring Boot 3.x**, **PostgreSQL**, and **Redis**.

---

## ✨ Features

| Feature | Details |
|---|---|
| Shorten URL | Base62 short codes (6 chars), deduplication |
| Custom alias | Choose your own short code |
| Redirect | `GET /{shortCode}` → 302 redirect, cache-aside via Redis |
| Analytics | Click count, creation date, last accessed time |
| Expiry | Optional per-link expiry (`expiresInDays`) |
| Profiles | `dev` (local) and `prod` (env-var driven) |
| Docs | Swagger UI at `/swagger-ui.html` |

---

## 🏗️ Architecture

```
client
  │
  ▼
UrlController          (REST layer)
  │
  ▼
UrlService / UrlServiceImpl   (business logic, Base62, dedup)
  │           │
  ▼           ▼
UrlRepository       RedisTemplate
(PostgreSQL / JPA)  (cache-aside, TTL 24h)
```

### Project Structure

```
src/main/java/com/urlshortner/
├── UrlShortnerApplication.java
├── config/
│   ├── AppProperties.java
│   └── RedisConfig.java
├── controller/
│   └── UrlController.java
├── dto/
│   ├── ShortenRequest.java
│   ├── ShortenResponse.java
│   ├── UrlStatsResponse.java
│   └── ErrorResponse.java
├── entity/
│   └── UrlEntity.java
├── exception/
│   ├── CustomAliasAlreadyExistsException.java
│   ├── GlobalExceptionHandler.java
│   ├── UrlExpiredException.java
│   └── UrlNotFoundException.java
├── repository/
│   └── UrlRepository.java
└── service/
    ├── Base62Service.java
    ├── UrlService.java
    └── UrlServiceImpl.java
```

---

## 🚀 Quick Start (Local)

**Prerequisites:** Java 17+, Maven 3.9+, PostgreSQL 15+, Redis 7+

```bash
# 1. Create the database (if not already created)
psql -U postgres -c "CREATE DATABASE urlshortener;"

# 2. Start Redis (if not running)
redis-server

# 3. Run the app with the dev profile
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

The API is available at `http://localhost:8080`.
Swagger UI: `http://localhost:8080/swagger-ui.html`

> **Dev defaults** — PostgreSQL: `localhost:5432`, user `postgres`, password `admin`.
> Adjust in `src/main/resources/application-dev.yml` if needed.

---

## 📦 API Reference

### POST `/api/url/shorten`
Shorten a URL.

**Request body:**
```json
{
  "originalUrl": "https://www.example.com/some/very/long/path",
  "customAlias": "my-link",         // optional
  "expiresInDays": 30               // optional, default: 365
}
```

**Response `201 Created`:**
```json
{
  "shortCode": "my-link",
  "shortUrl": "http://localhost:8080/my-link",
  "originalUrl": "https://www.example.com/some/very/long/path",
  "createdAt": "2026-05-01T00:39:00",
  "expiresAt": "2026-05-31T00:39:00"
}
```

---

### GET `/{shortCode}`
Redirect to the original URL.

- **302 Found** — with `Location` header set to the original URL
- **404 Not Found** — short code doesn't exist
- **410 Gone** — link has expired

```bash
curl -L http://localhost:8080/my-link
```

---

### GET `/api/url/{shortCode}/stats`
Get analytics for a short URL.

**Response `200 OK`:**
```json
{
  "shortCode": "my-link",
  "shortUrl": "http://localhost:8080/my-link",
  "originalUrl": "https://www.example.com/some/very/long/path",
  "clickCount": 42,
  "createdAt": "2026-05-01T00:39:00",
  "lastAccessedAt": "2026-05-01T12:00:00",
  "expiresAt": "2026-05-31T00:39:00",
  "expired": false
}
```

---

## 🔥 Example `curl` Commands

```bash
BASE_URL=http://localhost:8080

# Shorten a URL
curl -s -X POST "$BASE_URL/api/url/shorten" \
  -H "Content-Type: application/json" \
  -d '{"originalUrl":"https://www.google.com"}' | jq .

# Shorten with custom alias and expiry
curl -s -X POST "$BASE_URL/api/url/shorten" \
  -H "Content-Type: application/json" \
  -d '{"originalUrl":"https://github.com","customAlias":"gh","expiresInDays":90}' | jq .

# Redirect (follow redirect)
curl -L "$BASE_URL/gh"

# Stats
curl -s "$BASE_URL/api/url/gh/stats" | jq .
```

---

## ⚙️ Configuration

| Property | Default | Description |
|---|---|---|
| `app.base-url` | `http://localhost:8080` | Base URL for short links |
| `app.short-code-length` | `6` | Length of auto-generated codes |
| `app.default-expiry-days` | `365` | Default link expiry |
| `app.cache.short-url-ttl-seconds` | `86400` | Redis TTL (24h) |
| `spring.datasource.*` | (see `application-dev.yml`) | PostgreSQL connection |
| `spring.data.redis.*` | `localhost:6379` | Redis connection |

---

## 🗄️ Database Schema

```sql
CREATE TABLE urls (
    id           BIGSERIAL PRIMARY KEY,
    original_url TEXT          NOT NULL,
    short_code   VARCHAR(20)   NOT NULL UNIQUE,
    custom_alias VARCHAR(50),
    created_at   TIMESTAMP     NOT NULL DEFAULT NOW(),
    expires_at   TIMESTAMP,
    click_count  BIGINT        NOT NULL DEFAULT 0,
    last_accessed_at TIMESTAMP
);

CREATE UNIQUE INDEX idx_short_code   ON urls(short_code);
CREATE        INDEX idx_original_url ON urls(original_url);
```

> Hibernate generates the schema automatically on startup (`ddl-auto: update`).

---

## 🧰 Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.2 |
| Build | Maven 3.9 |
| Database | PostgreSQL 16 |
| Cache | Redis 7 |
| ORM | Spring Data JPA / Hibernate |
| Validation | Hibernate Validator |
| Boilerplate | Lombok |
| API Docs | SpringDoc OpenAPI 3 (Swagger UI) |
