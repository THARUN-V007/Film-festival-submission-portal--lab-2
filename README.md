# Film Festival Submission Portal (Spring Boot Lab 03)

A Spring Boot REST API for managing filmmaker profiles (`FilmmakerProfile`) and their draft film entries (`FilmEntry`), extended for Lab 03 with strict Jakarta Bean Validation, database-level pagination, custom exceptions, and centralized standardized error handling. Data is stored in a file-based H2 database so records persist across restarts.

- **Base package:** `edu.sst.filmfestivalsubmissionportal`
- **Main class:** `FilmFestivalSubmissionPortalApplication`
- **Stack:** Eclipse Temurin Java `17`, Spring Boot `3.5.16`, Maven Wrapper (`3.10.2`), Spring Data JPA (Hibernate `6.6.53.Final`), Jakarta Bean Validation, H2 (`2.3.232`), JUnit 5 & Spring Boot Test

---

## How to Run

### Requirements
- Java 17 (`JAVA_HOME` pointing to JDK 17)
- No global Maven install needed (use the included Maven Wrapper)

### Build and Test
```powershell
.\mvnw.cmd clean verify
```

### Start the Server
```powershell
.\mvnw.cmd spring-boot:run
```
Or run the packaged JAR:
```powershell
java -jar target/film-festival-submission-portal-0.0.1-SNAPSHOT.jar
```
The API runs at `http://localhost:8080`.

---

## Database Configuration

Configured in `src/main/resources/application.properties`:

- `spring.datasource.url=jdbc:h2:file:./data/filmfest`
- `spring.jpa.hibernate.ddl-auto=update`
- `spring.jpa.open-in-view=false`
- `spring.jackson.deserialization.accept-float-as-int=false`

The application writes runtime data to `./data/filmfest.mv.db` (ignored by Git). Automated tests use an isolated in-memory H2 database (`jdbc:h2:mem:filmfest-test`) and a temporary file-based DB under `target/phase5-persist-db`.

Stop the server cleanly (`Ctrl+C`) instead of force-killing so H2 flushes writes to disk.

---

## Endpoints (13 Total)

### Filmmaker Profiles (`/api/profiles`)

| Method | Path | Method Name | Success Status | Query / Path Parameters |
| --- | --- | --- | --- | --- |
| `POST` | `/api/profiles` | `create` | `201 Created` | Validated `FilmmakerProfileCreateRequest` |
| `GET` | `/api/profiles` | `findAll` | `200 OK` | `page` (default `0`, min `0`), `size` (default `10`, `1–100`) |
| `GET` | `/api/profiles/{id}` | `findById` | `200 OK` | `id` (positive integer) |
| `PUT` | `/api/profiles/{id}` | `replace` | `200 OK` | `id` (positive), `FilmmakerProfileReplaceRequest` |
| `PATCH` | `/api/profiles/{id}` | `patch` | `200 OK` | `id` (positive), `FilmmakerProfilePatchRequest` |
| `GET` | `/api/profiles/search` | `searchByTag` | `200 OK` | `tag` (required, trimmed `1–40`), `page`, `size` |

### Film Entries (`/api/listings`)

| Method | Path | Method Name | Success Status | Query / Path Parameters |
| --- | --- | --- | --- | --- |
| `POST` | `/api/listings` | `create` | `201 Created` | Validated `FilmEntryCreateRequest` |
| `GET` | `/api/listings` | `findAll` | `200 OK` | `page` (default `0`, min `0`), `size` (default `10`, `1–100`) |
| `GET` | `/api/listings/{id}` | `findById` | `200 OK` | `id` (positive integer) |
| `PUT` | `/api/listings/{id}` | `replace` | `200 OK` | `id` (positive), `FilmEntryReplaceRequest` |
| `PATCH` | `/api/listings/{id}` | `patch` | `200 OK` | `id` (positive), `FilmEntryPatchRequest` |
| `GET` | `/api/listings/search` | `searchByTag` | `200 OK` | `tag` (required, trimmed `1–40`), `page`, `size` |
| `GET` | `/api/listings/by-owner/{ownerId}` | `findByOwnerId` | `200 OK` | `ownerId` (positive), `page`, `size` |

---

## Pagination

All five collection endpoints (`GET /api/profiles`, `GET /api/profiles/search`, `GET /api/listings`, `GET /api/listings/search`, `GET /api/listings/by-owner/{ownerId}`) paginate in the database using Spring Data `Pageable`, sort consistently by generated `id` ascending, and use explicit `COUNT(DISTINCT ...)` queries for tag searches so entities with multiple matching case-variant tags are counted once.

- **Defaults:** `page=0`, `size=10`
- **Valid ranges:** `page >= 0`, `1 <= size <= 100`
- **Empty / out-of-range pages:** return `200 OK` with `content: []` and accurate totals. When `totalElements == 0`, both `first` and `last` are `true`.
- **Large page indices:** when `page * size > Integer.MAX_VALUE`, only a DB count query runs so no offset overflow occurs.

**Sample pagination response (`FilmmakerProfilePageResponse` / `FilmEntryPageResponse`):**
```json
{
  "content": [
    {
      "id": 1,
      "name": "Mira Sen",
      "email": "mira@example.test",
      "bio": "Independent documentary filmmaker",
      "tags": ["documentary"]
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

---

## Validation Rules

| Field | Rule |
| --- | --- |
| `name` / `title` | Required (CREATE/PUT), nonblank, `2–100` characters after trimming |
| `email` | Required (CREATE/PUT), valid email format, at most `254` characters after trimming (stored lowercase; unique case-insensitively) |
| `bio` / `synopsis` | Required (CREATE/PUT), nonblank, `5–1000` characters after trimming |
| `tags` | Required array (CREATE/PUT), `0–10` elements counted **before deduplication** |
| Each tag element | Non-null, nonblank, `1–40` characters after trimming |
| `ownerId` | Required positive integer on CREATE/PUT; must reference an existing filmmaker (`404` if missing) |
| Path IDs / `ownerId` | Positive integer (`> 0`) |
| Search `tag` | Required, nonblank, `1–40` characters after trimming |

**Strict JSON typing:** `JacksonConfig` and `spring.jackson.deserialization.accept-float-as-int=false` reject scalar coercions such as numeric strings for `ownerId`, fractional numbers (`1.5`, `1.0`), or numbers/booleans for text fields and tag elements (`400 Bad Request`).

**PUT vs PATCH semantics:**
- `PUT` replaces the full editable record. Missing required fields (including omitted `tags`) return `400 Bad Request`.
- `PATCH` updates only supplied fields using `@JsonIgnore` presence flags set in each setter. Omitted fields remain unchanged.
- Explicit JSON `null` for required fields returns `400 Bad Request` with the field name in `errors`.
- `"tags": []` clears stored tags.
- `{}` is a valid no-op (`200 OK` if record exists, `404 Not Found` if missing).
- Failed updates roll back transactionally and leave stored data unchanged.

---

## Custom Exceptions & Global Error Handling

Custom exceptions in `edu.sst.filmfestivalsubmissionportal.exception`:
- `FilmmakerProfileNotFoundException` → `404 Not Found`
- `FilmEntryNotFoundException` → `404 Not Found`
- `DuplicateFilmmakerProfileEmailException` → `409 Conflict`
- `InvalidRequestException` → `400 Bad Request` (carries optional field-level error map)

`GlobalExceptionHandler` (`@RestControllerAdvice`) returns `ErrorResponse` JSON with exact fields `status`, `message`, `path`, and `errors` (never `null`; `{}` for non-field errors):

- `handleFilmmakerProfileNotFound` (`404`)
- `handleFilmEntryNotFound` (`404`)
- `handleDuplicateFilmmakerProfileEmail` (`409`)
- `handleInvalidRequest` (`400`)
- `handleBodyValidation` (`MethodArgumentNotValidException` → `400`, field errors populated)
- `handleParameterValidation` (`ConstraintViolationException` / `HandlerMethodValidationException` → `400`, parameter errors populated)
- `handleMalformedRequest` (unreadable body, wrong type, missing parameter → `400`)
- `catchAll` (`Exception` → `500`, message `"Internal server error"`, `errors: {}`, cause logged server-side)

Framework HTTP errors (`405 Method Not Allowed`, `415 Unsupported Media Type`, `406 Not Acceptable`, `404 NoResourceFoundException`) preserve their original status codes and headers.

**Sample validation error response (`400 Bad Request`):**
```json
{
  "status": 400,
  "message": "Validation failed",
  "path": "/api/profiles",
  "errors": {
    "name": "Name must be between 2 and 100 characters"
  }
}
```

**Sample internal error response (`500 Internal Server Error`):**
```json
{
  "status": 500,
  "message": "Internal server error",
  "path": "/api/profiles/1",
  "errors": {}
}
```

---

## Sample Workflow (`curl`)

```bash
# 1. Create Mira Sen (201)
curl -X POST http://localhost:8080/api/profiles \
  -H "Content-Type: application/json" \
  -d '{"name":"Mira Sen","email":"mira@example.test","bio":"Independent documentary filmmaker","tags":["documentary"]}'

# 2. Create Night Market under Mira Sen (use returned id as ownerId) (201)
curl -X POST http://localhost:8080/api/listings \
  -H "Content-Type: application/json" \
  -d '{"title":"Night Market","synopsis":"Short documentary about an evening market","tags":["short-film"],"ownerId":1}'

# 3. Search both by tag (case-insensitive, paginated) (200)
curl "http://localhost:8080/api/profiles/search?tag=DOCUMENTARY&page=0&size=10"
curl "http://localhost:8080/api/listings/search?tag=Short-Film&page=0&size=10"

# 4. List entries belonging to Mira Sen (paginated) (200)
curl "http://localhost:8080/api/listings/by-owner/1?page=0&size=10"
```

---

## Postman Collection

Import `postman/Film_Festival_Submission_Portal.postman_collection.json`. It covers all 13 endpoints with pagination parameters plus representative Lab 03 error and boundary checks (invalid page/size, out-of-range page, unknown owner, invalid body, duplicate email, standardized error JSON). After running `POST /api/profiles` or `POST /api/listings`, copy the returned `id` into the collection variables `profileId` and `listingId`.

*(Note: The Postman collection JSON was validated structurally; Postman Desktop itself was not executed.)*

---

## Verification Summary

- **`.\mvnw.cmd clean verify`:** `BUILD SUCCESS` on Java `17.0.21.1` (Spring Boot `3.5.16`).
- **Automated tests (`30/30` passing, `0` failures, `0` errors, `0` skipped):**
  - `FilePersistenceVerificationTest` (`1`) — file-based H2 persistence across graceful context restart.
  - `FilmFestivalIntegrationTests` (`27`) — CRUD, validation boundaries (trimmed lengths, tag count pre-dedup, strict JSON types, fractional `ownerId`), pagination on all 5 endpoints (defaults, sorting, distinct counts, empty/out-of-range/max-int offset), field-specific `ErrorResponse` checks, rollback on failed updates, `405`/`415`/`406` preservation.
  - `FilmFestivalSubmissionPortalApplicationTests` (`1`) — Spring context startup check.
  - `GlobalExceptionHandlerCatchAllTest` (`1`) — simulated unexpected exception verifying safe `500` `Internal server error` with `errors: {}`.
