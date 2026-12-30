package edu.sst.filmfestivalsubmissionportal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.sst.filmfestivalsubmissionportal.repository.FilmEntryRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmmakerProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FilmFestivalIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FilmEntryRepository entryRepository;

    @Autowired
    private FilmmakerProfileRepository profileRepository;

    @BeforeEach
    void setUp() {
        entryRepository.deleteAll();
        profileRepository.deleteAll();
    }

    // --- Section A: Filmmaker profile creation ---

    @Test
    void profileCreateValidAndDuplicateEmailRules() throws Exception {
        String body = """
                {
                  "name": "Mira Sen",
                  "email": "MIRA@example.test",
                  "bio": "Independent documentary filmmaker",
                  "tags": ["documentary"]
                }
                """;
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Mira Sen"))
                .andExpect(jsonPath("$.email").value("mira@example.test"))
                .andExpect(jsonPath("$.bio").value("Independent documentary filmmaker"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("documentary")));

        // Exact duplicate (409)
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Other",
                                  "email": "mira@example.test",
                                  "bio": "Other bio",
                                  "tags": []
                                }
                                """))
                .andExpect(status().isConflict());

        // Case-insensitive duplicate (409)
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Other",
                                  "email": "MiRa@EXAMPLE.test",
                                  "bio": "Other bio",
                                  "tags": []
                                }
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void profileCreateRejectsInvalidBlankMissingAndOversizedInputs() throws Exception {
        // Missing required field
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "bio": "Bio", "tags": [] }
                                """))
                .andExpect(status().isBadRequest());

        // Blank required field
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "   ", "email": "a@example.test", "bio": "Bio", "tags": [] }
                                """))
                .andExpect(status().isBadRequest());

        // Invalid email format
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "not-an-email", "bio": "Bio", "tags": [] }
                                """))
                .andExpect(status().isBadRequest());

        // Blank tag and null tag
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "a@example.test", "bio": "Bio", "tags": ["  "] }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "a@example.test", "bio": "Bio", "tags": [null] }
                                """))
                .andExpect(status().isBadRequest());

        // Oversized name (>255), email (>255), bio (>1000), tag (>255) -> 400 (not 500 or 409)
        String long256 = "a".repeat(256);
        String long1001 = "b".repeat(1001);

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "%s", "email": "longname@example.test", "bio": "Bio", "tags": [] }
                                """.formatted(long256)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "%s@example.test", "bio": "Bio", "tags": [] }
                                """.formatted(long256)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "longbio@example.test", "bio": "%s", "tags": [] }
                                """.formatted(long1001)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "longtag@example.test", "bio": "Bio", "tags": ["%s"] }
                                """.formatted(long256)))
                .andExpect(status().isBadRequest());
    }

    // --- Section B: Filmmaker profile retrieval ---

    @Test
    void profileRetrievalHandlesEmptyFoundMissingAndInvalidId() throws Exception {
        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        long miraId = createProfile("Mira Sen", "mira@example.test", "Doc filmmaker", "[\"documentary\"]");

        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/profiles/{id}", miraId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(miraId));

        mockMvc.perform(get("/api/profiles/99999"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/profiles/not-a-number"))
                .andExpect(status().isBadRequest());
    }

    // --- Section C: Filmmaker profile PUT ---

    @Test
    void profilePutReplacesStateAndEnforcesRules() throws Exception {
        long miraId = createProfile("Mira Sen", "mira@example.test", "Old bio", "[\"documentary\"]");
        createProfile("Arjun Rao", "arjun@example.test", "Drama filmmaker", "[\"drama\"]");

        // Full replacement retaining own email succeeds and preserves generated ID
        mockMvc.perform(put("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": 9999,
                                  "name": "Mira Sen Updated",
                                  "email": "mira@example.test",
                                  "bio": "New bio",
                                  "tags": ["indie", "non-fiction"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(miraId))
                .andExpect(jsonPath("$.name").value("Mira Sen Updated"))
                .andExpect(jsonPath("$.bio").value("New bio"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("indie", "non-fiction")));

        // Missing required fields -> 400
        mockMvc.perform(put("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Only Name" }
                                """))
                .andExpect(status().isBadRequest());

        // Omitted tags on PUT -> 400 (must not silently clear tags)
        mockMvc.perform(put("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Mira Sen Updated",
                                  "email": "mira@example.test",
                                  "bio": "New bio"
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Conflicting email -> 409
        mockMvc.perform(put("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Mira Sen",
                                  "email": "ARJUN@example.test",
                                  "bio": "Bio",
                                  "tags": []
                                }
                                """))
                .andExpect(status().isConflict());

        // Nonexistent profile -> 404
        mockMvc.perform(put("/api/profiles/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ghost",
                                  "email": "ghost@example.test",
                                  "bio": "Bio",
                                  "tags": []
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    // --- Section D: Filmmaker profile PATCH ---

    @Test
    void profilePatchUpdatesOnlySuppliedFieldsAndRollsBackOnFailure() throws Exception {
        long miraId = createProfile("Mira Sen", "mira@example.test", "Original bio", "[\"documentary\", \"indie\"]");
        createProfile("Arjun Rao", "arjun@example.test", "Drama filmmaker", "[\"drama\"]");

        // Update name only (also tests unexpected id & internal *Present flags cannot alter state)
        mockMvc.perform(patch("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "id": 777, "name": "Mira S.", "emailPresent": false }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(miraId))
                .andExpect(jsonPath("$.name").value("Mira S."))
                .andExpect(jsonPath("$.email").value("mira@example.test"))
                .andExpect(jsonPath("$.bio").value("Original bio"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("documentary", "indie")));

        // Update email only
        mockMvc.perform(patch("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "MIRA.NEW@example.test" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("mira.new@example.test"))
                .andExpect(jsonPath("$.name").value("Mira S."));

        // Failed patch (valid name + duplicate email) must NOT partially modify stored record
        mockMvc.perform(patch("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Should Not Persist", "email": "arjun@example.test" }
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/profiles/{id}", miraId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mira S."))
                .andExpect(jsonPath("$.email").value("mira.new@example.test"));

        // Explicit JSON null -> 400
        mockMvc.perform(patch("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": null }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": null }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "bio": null }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tags": null }
                                """))
                .andExpect(status().isBadRequest());

        // Invalid email format -> 400
        mockMvc.perform(patch("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "bad-email" }
                                """))
                .andExpect(status().isBadRequest());

        // Update tags, then clear tags with empty array
        mockMvc.perform(patch("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tags": ["festival"] }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags", containsInAnyOrder("festival")));

        mockMvc.perform(patch("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tags": [] }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags", hasSize(0)));

        // Nonexistent profile -> 404
        mockMvc.perform(patch("/api/profiles/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "bio": "Ghost" }
                                """))
                .andExpect(status().isNotFound());
    }

    // --- Section E: Filmmaker profile tag search ---

    @Test
    void profileTagSearchIsExactCaseInsensitiveAndDistinct() throws Exception {
        long miraId = createProfile("Mira Sen", "mira@example.test", "Bio", "[\"documentary\", \"DOCUMENTARY\"]");

        mockMvc.perform(get("/api/profiles/search").param("tag", "DoCuMeNtArY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(miraId));

        mockMvc.perform(get("/api/profiles/search").param("tag", "doc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/profiles/search").param("tag", "unknown"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/profiles/search"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/profiles/search").param("tag", "   "))
                .andExpect(status().isBadRequest());
    }

    // --- Sections F, G, H, I, J, K: Film entry full lifecycle ---

    @Test
    void filmEntryCreateRetrievePutPatchSearchAndByOwner() throws Exception {
        // Empty listings initially
        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        long miraId = createProfile("Mira Sen", "mira@example.test", "Doc maker", "[\"documentary\"]");
        long arjunId = createProfile("Arjun Rao", "arjun@example.test", "Drama maker", "[\"drama\"]");

        // Owner with no films returns []
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", arjunId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Nonexistent owner returns 404
        mockMvc.perform(get("/api/listings/by-owner/99999"))
                .andExpect(status().isNotFound());

        // Create two films under Mira Sen
        long film1 = createEntry("Night Market", "Short documentary about an evening market", "[\"short-film\", \"SHORT-FILM\"]", miraId);
        long film2 = createEntry("Harbor Dawn", "Early morning at the docks", "[\"documentary\"]", miraId);

        // Create one film under Arjun Rao
        long film3 = createEntry("Monsoon Train", "Journey through Western Ghats", "[\"drama\"]", arjunId);

        // List all returns 3; by-owner excludes other owner
        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", miraId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder((int) film1, (int) film2)));

        // Retrieve returns ownerId and NOT nested owner entity
        mockMvc.perform(get("/api/listings/{id}", film1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerId").value(miraId))
                .andExpect(jsonPath("$.owner").doesNotExist());

        mockMvc.perform(get("/api/listings/99999"))
                .andExpect(status().isNotFound());

        // Tag search exact, mixed-case, distinct, no partial match, no match empty, blank/missing 400
        mockMvc.perform(get("/api/listings/search").param("tag", "Short-Film"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(film1));

        mockMvc.perform(get("/api/listings/search").param("tag", "short"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/listings/search").param("tag", "sci-fi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/listings/search"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/listings/search").param("tag", ""))
                .andExpect(status().isBadRequest());

        // PUT full replace including valid owner change
        mockMvc.perform(put("/api/listings/{id}", film2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": 888,
                                  "title": "Harbor Dawn (Final)",
                                  "synopsis": "Final cut of Harbor Dawn",
                                  "tags": ["feature"],
                                  "ownerId": %d
                                }
                                """.formatted(arjunId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(film2))
                .andExpect(jsonPath("$.title").value("Harbor Dawn (Final)"))
                .andExpect(jsonPath("$.ownerId").value(arjunId))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("feature")));

        // Failed PUT (nonexistent owner) preserves stored data
        mockMvc.perform(put("/api/listings/{id}", film2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Should Not Save",
                                  "synopsis": "Bad owner",
                                  "tags": [],
                                  "ownerId": 99999
                                }
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/listings/{id}", film2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Harbor Dawn (Final)"))
                .andExpect(jsonPath("$.ownerId").value(arjunId));

        // PUT missing required field -> 400; omitted tags -> 400; nonexistent film -> 404
        mockMvc.perform(put("/api/listings/{id}", film2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Incomplete" }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/listings/{id}", film2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Harbor Dawn (Final)",
                                  "synopsis": "Final cut of Harbor Dawn",
                                  "ownerId": %d
                                }
                                """.formatted(arjunId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/listings/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "X", "synopsis": "Y", "tags": [], "ownerId": %d }
                                """.formatted(miraId)))
                .andExpect(status().isNotFound());

        // PATCH title only preserves synopsis, tags, ownerId
        mockMvc.perform(patch("/api/listings/{id}", film1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "id": 555, "title": "Night Market v2" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(film1))
                .andExpect(jsonPath("$.title").value("Night Market v2"))
                .andExpect(jsonPath("$.synopsis").value("Short documentary about an evening market"))
                .andExpect(jsonPath("$.ownerId").value(miraId));

        // PATCH synopsis only
        mockMvc.perform(patch("/api/listings/{id}", film1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "synopsis": "Updated synopsis" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.synopsis").value("Updated synopsis"))
                .andExpect(jsonPath("$.title").value("Night Market v2"));

        // PATCH owner reassignment
        mockMvc.perform(patch("/api/listings/{id}", film1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "ownerId": %d }
                                """.formatted(arjunId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerId").value(arjunId));

        // Failed PATCH (valid title + nonexistent owner) rolls back
        mockMvc.perform(patch("/api/listings/{id}", film1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Rolled Back", "ownerId": 99999 }
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/listings/{id}", film1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Night Market v2"))
                .andExpect(jsonPath("$.ownerId").value(arjunId));

        // PATCH empty tags clears tags; explicit null -> 400; nonexistent film -> 404
        mockMvc.perform(patch("/api/listings/{id}", film3)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tags": [] }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags", hasSize(0)));

        mockMvc.perform(patch("/api/listings/{id}", film3)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": null }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/listings/{id}", film3)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "ownerId": null }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/listings/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Ghost" }
                                """))
                .andExpect(status().isNotFound());

        assertEquals(3, entryRepository.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{ \"title\": \"\", \"synopsis\": \"S\", \"tags\": [], \"ownerId\": 1 }",
            "{ \"title\": \"T\", \"synopsis\": \"\", \"tags\": [], \"ownerId\": 1 }",
            "{ \"title\": \"T\", \"synopsis\": \"S\", \"tags\": [\" \"], \"ownerId\": 1 }",
            "{ \"title\": \"T\", \"synopsis\": \"S\", \"tags\": [null], \"ownerId\": 1 }",
            "{ \"title\": \"T\", \"synopsis\": \"S\", \"tags\": [] }",
            "{ \"title\": \"T\", \"synopsis\": \"S\", \"tags\": [], \"ownerId\": 0 }",
            "{ \"title\": \"T\", \"synopsis\": \"S\", \"tags\": [], \"ownerId\": -5 }"
    })
    void filmEntryCreateRejectsInvalidPayloads(String payload) throws Exception {
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest());
    }

    @Test
    void filmEntryCreateRejectsOversizedFieldsAndUnknownOwner() throws Exception {
        long miraId = createProfile("Mira Sen", "mira@example.test", "Bio", "[]");
        String long256 = "t".repeat(256);
        String long2001 = "s".repeat(2001);

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "%s", "synopsis": "S", "tags": [], "ownerId": %d }
                                """.formatted(long256, miraId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "T", "synopsis": "%s", "tags": [], "ownerId": %d }
                                """.formatted(long2001, miraId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "T", "synopsis": "S", "tags": ["%s"], "ownerId": %d }
                                """.formatted(long256, miraId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Orphan", "synopsis": "S", "tags": [], "ownerId": 99999 }
                                """))
                .andExpect(status().isNotFound());
    }

    // --- Section L: General API behaviour ---

    @Test
    void malformedJsonAndWrongFieldTypesReturnBadRequest() throws Exception {
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ malformed json"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "T", "synopsis": "S", "tags": [], "ownerId": "not-a-number" }
                                """))
                .andExpect(status().isBadRequest());
    }

    private long createProfile(String name, String email, String bio, String tagsJson) throws Exception {
        String body = """
                { "name": "%s", "email": "%s", "bio": "%s", "tags": %s }
                """.formatted(name, email, bio, tagsJson);
        MvcResult result = mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }

    private long createEntry(String title, String synopsis, String tagsJson, long ownerId) throws Exception {
        String body = """
                { "title": "%s", "synopsis": "%s", "tags": %s, "ownerId": %d }
                """.formatted(title, synopsis, tagsJson, ownerId);
        MvcResult result = mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }
}
