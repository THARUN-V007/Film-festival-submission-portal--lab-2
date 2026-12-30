# Film Festival Submission Portal (Spring Boot Lab 02)

A Spring Boot 3.5.16 REST API for managing filmmaker profiles (`FilmmakerProfile`) and their draft film entries (`FilmEntry`), persisted in a file-based H2 relational database.

- **Base package:** `edu.sst.filmfestivalsubmissionportal`
- **Entry point:** `FilmFestivalSubmissionPortalApplication`
- **Stack:** Java 17, Spring Boot 3.5.16, Maven Wrapper (`mvnw` / `mvnw.cmd`), Spring Data JPA (Hibernate), Jakarta Bean Validation, H2 (file-based)

---

## Setup & Running

### Prerequisites
- Java 17 (`JAVA_HOME` pointing to JDK 17)
- No global Maven installation required (uses Maven Wrapper)

### Build & Run Tests
```powershell
.\mvnw.cmd clean verify
```
Automated tests run against an isolated in-memory H2 database (`jdbc:h2:mem:filmfest-test`) and never modify the application database.

### Start the Application
```powershell
.\mvnw.cmd spring-boot:run
```
Or run the packaged JAR:
```powershell
java -jar target/film-festival-submission-portal-0.0.1-SNAPSHOT.jar
```
The API listens on `http://localhost:8080`.

---

## Database Configuration

Configured in `src/main/resources/application.properties`:

- `spring.datasource.url=jdbc:h2:file:./data/filmfest`
- `spring.jpa.hibernate.ddl-auto=update`
- `spring.jpa.open-in-view=false`

Data persists across restarts in `./data/filmfest.mv.db` (excluded from Git via `.gitignore`).

> **Graceful shutdown note:** Stop the running application gracefully (e.g., `Ctrl+C` in the terminal) rather than force-killing the process, so H2 flushes its default write-delay buffer cleanly.

---

## DTO & Update Design Decisions

- **Separate DTOs:** `CreateRequest`, `ReplaceRequest`, `PatchRequest`, and `Response` classes exist for both `FilmmakerProfile` and `FilmEntry` under `edu.sst.filmfestivalsubmissionportal.dto`.
- **No entity exposure:** Controllers only accept/return DTOs. `FilmEntryResponse` returns `ownerId` rather than a nested `FilmmakerProfile` entity.
- **Validation & normalization:**
  - Required strings (`name`, `email`, `bio`, `title`, `synopsis`) must be non-blank and within DB column limits (`255` for `name`/`email`/`title`/tags, `1000` for `bio`, `2000` for `synopsis`).
  - Emails are trimmed, lowercased, and enforced unique case-insensitively (`409 Conflict` on duplicate). Updating a profile while keeping its own email succeeds.
  - `tags` elements cannot be `null` or blank.
  - `ownerId` must be positive (`> 0`) and reference an existing `FilmmakerProfile` (`404 Not Found` otherwise).
  - Generated IDs are never accepted as editable fields.
- **PUT semantics:** Replaces the complete editable state. Missing required fields (including omitted `tags`) return `400 Bad Request`.
- **PATCH semantics (explicit-`null` policy):**
  - **Omitted field:** preserves the existing stored value.
  - **Explicit JSON `null`:** rejected with `400 Bad Request`.
  - **Empty `tags` array (`[]`):** intentionally clears stored tags.
  - **Supplied non-null value:** validated and updated atomically inside `@Transactional`.
  - Internal `*Present` boolean flags are marked `@JsonIgnore` and cannot be manipulated via request JSON.
- **Tag search:** Parameterized JPQL queries perform exact, case-insensitive, `DISTINCT` full-tag matching. Missing/blank `tag` query parameters return `400 Bad Request`; no matches return `[]`.

---

## API Endpoints (13 Total)

### Filmmaker Profiles (`/api/profiles`)

| Method | Path | Controller Method | Success |
| --- | --- | --- | --- |
| `POST` | `/api/profiles` | `create` | `201 Created` |
| `GET` | `/api/profiles` | `findAll` | `200 OK` |
| `GET` | `/api/profiles/{id}` | `findById` | `200 OK` |
| `PUT` | `/api/profiles/{id}` | `replace` | `200 OK` |
| `PATCH` | `/api/profiles/{id}` | `patch` | `200 OK` |
| `GET` | `/api/profiles/search?tag={tag}` | `searchByTag` | `200 OK` |

### Film Entries (`/api/listings`)

| Method | Path | Controller Method | Success |
| --- | --- | --- | --- |
| `POST` | `/api/listings` | `create` | `201 Created` |
| `GET` | `/api/listings` | `findAll` | `200 OK` |
| `GET` | `/api/listings/{id}` | `findById` | `200 OK` |
| `PUT` | `/api/listings/{id}` | `replace` | `200 OK` |
| `PATCH` | `/api/listings/{id}` | `patch` | `200 OK` |
| `GET` | `/api/listings/search?tag={tag}` | `searchByTag` | `200 OK` |
| `GET` | `/api/listings/by-owner/{ownerId}` | `findByOwnerId` | `200 OK` |

Error status codes: `400` (invalid input / explicit `null` / blank search), `404` (missing profile, listing, or owner), `409` (duplicate contact email).

---

## Sample Walkthrough (`curl`)

```bash
# 1. Create Mira Sen (201)
curl -X POST http://localhost:8080/api/profiles \
  -H "Content-Type: application/json" \
  -d '{"name":"Mira Sen","email":"mira@example.test","bio":"Independent documentary filmmaker","tags":["documentary"]}'

# 2. Create Night Market under Mira Sen (replace 1 with returned id) (201)
curl -X POST http://localhost:8080/api/listings \
  -H "Content-Type: application/json" \
  -d '{"title":"Night Market","synopsis":"Short documentary about an evening market","tags":["short-film"],"ownerId":1}'

# 3. Case-insensitive full-tag searches (200)
curl "http://localhost:8080/api/profiles/search?tag=DOCUMENTARY"
curl "http://localhost:8080/api/listings/search?tag=Short-Film"

# 4. Retrieve listings by owner (200)
curl http://localhost:8080/api/listings/by-owner/1
```

A ready-to-import Postman collection covering all 13 endpoints is included at `postman/Film_Festival_Submission_Portal.postman_collection.json`.

---

## Verification Summary

- **`.\mvnw.cmd clean verify`:** `BUILD SUCCESS` on Java `17.0.21.1` (Spring Boot `3.5.16`).
- **Automated tests:** `18/18` passed (`0` failures, `0` errors, `0` skipped):
  - `FilmFestivalSubmissionPortalApplicationTests` (`1`)
  - `FilmFestivalIntegrationTests` (`16`, covering Sections A–L including PUT omitted-`tags` rejection, PATCH explicit-`null` policy, transactional rollback, email uniqueness, tag search, and error statuses)
  - `FilePersistenceVerificationTest` (`1`, graceful context close & reopen against an isolated file-based H2 database)
- **Live HTTP verification:** All 13 endpoints and restart persistence verified against an isolated file-based H2 database (`data/filmfest.mv.db` preserved).
