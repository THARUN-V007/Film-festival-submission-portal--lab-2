# Film Festival Submission Portal (Spring Boot Lab 02)

A Spring Boot REST API for managing filmmaker profiles (`FilmmakerProfile`) and their draft film entries (`FilmEntry`). Everything is stored in a file-based H2 database so records persist across restarts.

- **Base package:** `edu.sst.filmfestivalsubmissionportal`
- **Main class:** `FilmFestivalSubmissionPortalApplication`
- **Stack:** Java 17, Spring Boot 3.5.16, Maven Wrapper, Spring Data JPA (Hibernate), Jakarta Bean Validation, H2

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
Or run the built JAR:
```powershell
java -jar target/film-festival-submission-portal-0.0.1-SNAPSHOT.jar
```
The API runs at `http://localhost:8080`.

---

## Database Notes

Configured in `src/main/resources/application.properties`:

- `spring.datasource.url=jdbc:h2:file:./data/filmfest`
- `spring.jpa.hibernate.ddl-auto=update`
- `spring.jpa.open-in-view=false`

The application writes its data to `./data/filmfest.mv.db` (ignored by Git).

When stopping the app, exit cleanly (for example, `Ctrl+C`) instead of force-killing the process so H2 finishes flushing its writes to disk.

---

## Design Decisions

- **DTOs only at the API boundary:** Both `FilmmakerProfile` and `FilmEntry` have separate `CreateRequest`, `ReplaceRequest`, `PatchRequest`, and `Response` DTOs in `edu.sst.filmfestivalsubmissionportal.dto`. Entities are never returned directly. `FilmEntryResponse` exposes `ownerId` instead of embedding the full `FilmmakerProfile` object.
- **Validation and normalization:**
  - Required text fields (`name`, `email`, `bio`, `title`, `synopsis`) cannot be blank and enforce the same length limits as the DB columns (`255` for `name`/`email`/`title`/tags, `1000` for `bio`, `2000` for `synopsis`).
  - Emails are trimmed and lowercased. Duplicate emails return `409 Conflict` regardless of letter case. Keeping your own email during `PUT` or `PATCH` is allowed.
  - Tags cannot contain `null` or blank values.
  - `ownerId` must be positive (`> 0`) and point to an existing filmmaker (`404 Not Found` otherwise).
  - Generated `id` values are read-only and never accepted from clients.
- **PUT vs PATCH:**
  - `PUT` replaces the full editable record. Missing required fields (including an omitted `tags` field) return `400 Bad Request`.
  - `PATCH` updates only the fields included in the JSON body and leaves omitted fields unchanged.
  - Sending explicit JSON `null` for any field in a `PATCH` request returns `400 Bad Request`.
  - Sending `"tags": []` intentionally clears stored tags.
  - The request DTOs track omitted vs supplied fields with `@JsonIgnore` boolean flags set inside each setter, so clients cannot tamper with them.
- **Tag search:** Parameterized JPQL queries match complete tags case-insensitively with `DISTINCT` so each record appears once. Missing or blank `tag` values return `400 Bad Request`; no matches return `[]`.

---

## Endpoints (13 Total)

### Filmmaker Profiles (`/api/profiles`)

| Method | Path | Controller Method | Success Status |
| --- | --- | --- | --- |
| `POST` | `/api/profiles` | `create` | `201 Created` |
| `GET` | `/api/profiles` | `findAll` | `200 OK` |
| `GET` | `/api/profiles/{id}` | `findById` | `200 OK` |
| `PUT` | `/api/profiles/{id}` | `replace` | `200 OK` |
| `PATCH` | `/api/profiles/{id}` | `patch` | `200 OK` |
| `GET` | `/api/profiles/search?tag={tag}` | `searchByTag` | `200 OK` |

### Film Entries (`/api/listings`)

| Method | Path | Controller Method | Success Status |
| --- | --- | --- | --- |
| `POST` | `/api/listings` | `create` | `201 Created` |
| `GET` | `/api/listings` | `findAll` | `200 OK` |
| `GET` | `/api/listings/{id}` | `findById` | `200 OK` |
| `PUT` | `/api/listings/{id}` | `replace` | `200 OK` |
| `PATCH` | `/api/listings/{id}` | `patch` | `200 OK` |
| `GET` | `/api/listings/search?tag={tag}` | `searchByTag` | `200 OK` |
| `GET` | `/api/listings/by-owner/{ownerId}` | `findByOwnerId` | `200 OK` |

Common error statuses: `400` (invalid input, explicit `null` on `PATCH`, blank search), `404` (missing profile, listing, or owner), `409` (duplicate contact email).

---

## Quick Walkthrough (`curl`)

```bash
# 1. Create Mira Sen (201)
curl -X POST http://localhost:8080/api/profiles \
  -H "Content-Type: application/json" \
  -d '{"name":"Mira Sen","email":"mira@example.test","bio":"Independent documentary filmmaker","tags":["documentary"]}'

# 2. Create Night Market under Mira Sen (use the id returned above) (201)
curl -X POST http://localhost:8080/api/listings \
  -H "Content-Type: application/json" \
  -d '{"title":"Night Market","synopsis":"Short documentary about an evening market","tags":["short-film"],"ownerId":1}'

# 3. Search both by tag (case-insensitive full match) (200)
curl "http://localhost:8080/api/profiles/search?tag=DOCUMENTARY"
curl "http://localhost:8080/api/listings/search?tag=Short-Film"

# 4. List entries belonging to Mira Sen (200)
curl http://localhost:8080/api/listings/by-owner/1
```

You can also import `postman/Film_Festival_Submission_Portal.postman_collection.json` (covers all 13 endpoints). Update the `profileId` and `listingId` collection variables with the actual `id` values returned by the `POST` requests.

---

## Verification Summary

- **`.\mvnw.cmd clean verify`:** `BUILD SUCCESS` on Java `17.0.21.1` (Spring Boot `3.5.16`).
- **Automated tests (`18/18` passing, `0` failures, `0` errors, `0` skipped):**
  - **In-memory integration tests (`jdbc:h2:mem:filmfest-test`):**
    - `FilmFestivalSubmissionPortalApplicationTests` (`1`) — Spring context startup check.
    - `FilmFestivalIntegrationTests` (`16`) — CRUD, validation (including omitted `tags` on `PUT`), explicit-`null` `PATCH` rejection, rollback on failed updates, case-insensitive email uniqueness, exact tag search, owner lookups, and HTTP status codes.
  - **Isolated file-based persistence test (`target/phase5-persist-db/filmfest`):**
    - `FilePersistenceVerificationTest` (`1`) — creates records in a file-based H2 database, closes the Spring context cleanly, reopens it against the same file, and confirms IDs, fields, tags, and `ownerId` survive.
- **Note:** Automated tests never touch the main `./data/filmfest.mv.db` file.
