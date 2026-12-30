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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

        // Exact duplicate (409) with standardized ErrorResponse
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Other Maker",
                                  "email": "mira@example.test",
                                  "bio": "Other valid bio",
                                  "tags": []
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.path").value("/api/profiles"))
                .andExpect(jsonPath("$.errors").isMap());

        // Case-insensitive duplicate (409)
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Other Maker",
                                  "email": "MiRa@EXAMPLE.test",
                                  "bio": "Other valid bio",
                                  "tags": []
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void profileCreateRejectsInvalidBlankMissingAndOversizedInputs() throws Exception {
        // Missing required field
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "bio": "Valid bio", "tags": [] }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.email").exists());

        // Omitted tags array on CREATE -> 400
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "notags@example.test", "bio": "Valid bio" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tags").exists());

        // Blank required field
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "   ", "email": "a@example.test", "bio": "Valid bio", "tags": [] }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());

        // Trimmed length below minimum (name < 2, bio < 5)
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "  A  ", "email": "a@example.test", "bio": "Valid bio", "tags": [] }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "a@example.test", "bio": "  abcd  ", "tags": [] }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.bio").exists());

        // Invalid email format
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "not-an-email", "bio": "Valid bio", "tags": [] }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists());

        // Blank tag and null tag
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "a@example.test", "bio": "Valid bio", "tags": ["  "] }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "a@example.test", "bio": "Valid bio", "tags": [null] }
                                """))
                .andExpect(status().isBadRequest());

        // 11 duplicate tags rejected BEFORE deduplication
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "tags11@example.test", "bio": "Valid bio",
                                  "tags": ["doc","doc","doc","doc","doc","doc","doc","doc","doc","doc","doc"] }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tags").exists());

        // Oversized name (>100), email (>254), bio (>1000), tag (>40) -> 400
        String long101 = "a".repeat(101);
        String long255Email = "e".repeat(243) + "@example.com"; // 255 chars
        String long1001 = "b".repeat(1001);
        String long41 = "t".repeat(41);

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "%s", "email": "longname@example.test", "bio": "Valid bio", "tags": [] }
                                """.formatted(long101)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "%s", "bio": "Valid bio", "tags": [] }
                                """.formatted(long255Email)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "longbio@example.test", "bio": "%s", "tags": [] }
                                """.formatted(long1001)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.bio").exists());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira", "email": "longtag@example.test", "bio": "Valid bio", "tags": ["%s"] }
                                """.formatted(long41)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void exactTrimmedBoundaryValuesAreAccepted() throws Exception {
        String name100 = "  " + "n".repeat(100) + "  ";
        String bio1000 = "  " + "b".repeat(1000) + "  ";
        String tag40 = "  " + "g".repeat(40) + "  ";
        String local64 = "e".repeat(64);
        String domain189 = "d".repeat(60) + "." + "d".repeat(60) + "." + "d".repeat(55) + ".example.com"; // 189 chars
        String email254 = local64 + "@" + domain189; // 254 chars total, RFC-valid local-part & labels

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "email": "%s",
                                  "bio": "%s",
                                  "tags": ["%s", "t2", "t3", "t4", "t5", "t6", "t7", "t8", "t9", "t10"]
                                }
                                """.formatted(name100, email254, bio1000, tag40)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("n".repeat(100)))
                .andExpect(jsonPath("$.bio").value("b".repeat(1000)))
                .andExpect(jsonPath("$.tags", hasSize(10)));

        // Minimum trimmed boundaries: name=2, bio=5, tag=1
        long profileId = createProfile("  Ab  ", "min@example.test", "  12345  ", "[\"  x  \"]");
        mockMvc.perform(get("/api/profiles/{id}", profileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ab"))
                .andExpect(jsonPath("$.bio").value("12345"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("x")));
    }

    // --- Section B: Filmmaker profile retrieval & pagination ---

    @Test
    void profileRetrievalHandlesEmptyFoundMissingAndInvalidId() throws Exception {
        // Empty collection page response (even on page=3, first=true and last=true)
        mockMvc.perform(get("/api/profiles").param("page", "3").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(3))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        long miraId = createProfile("Mira Sen", "mira@example.test", "Doc filmmaker", "[\"documentary\"]");

        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        mockMvc.perform(get("/api/profiles/{id}", miraId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(miraId));

        mockMvc.perform(get("/api/profiles/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/profiles/99999"))
                .andExpect(jsonPath("$.errors").isMap());

        mockMvc.perform(get("/api/profiles/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // Non-positive path IDs -> 400
        mockMvc.perform(get("/api/profiles/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.id").exists());

        mockMvc.perform(get("/api/profiles/-5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.id").exists());
    }

    // --- Section C: Filmmaker profile PUT ---

    @Test
    void profilePutReplacesStateAndEnforcesRules() throws Exception {
        long miraId = createProfile("Mira Sen", "mira@example.test", "Old valid bio", "[\"documentary\"]");
        createProfile("Arjun Rao", "arjun@example.test", "Drama filmmaker", "[\"drama\"]");

        mockMvc.perform(put("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": 9999,
                                  "name": "Mira Sen Updated",
                                  "email": "mira@example.test",
                                  "bio": "New valid bio",
                                  "tags": ["indie", "non-fiction"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(miraId))
                .andExpect(jsonPath("$.name").value("Mira Sen Updated"))
                .andExpect(jsonPath("$.bio").value("New valid bio"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("indie", "non-fiction")));

        // Missing required fields -> 400
        mockMvc.perform(put("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Only Name" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // Omitted tags on PUT -> 400
        mockMvc.perform(put("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Mira Sen Updated",
                                  "email": "mira@example.test",
                                  "bio": "New valid bio"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tags").exists());

        // Conflicting email -> 409
        mockMvc.perform(put("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Mira Sen",
                                  "email": "ARJUN@example.test",
                                  "bio": "Valid bio",
                                  "tags": []
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // Nonexistent profile -> 404
        mockMvc.perform(put("/api/profiles/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ghost",
                                  "email": "ghost@example.test",
                                  "bio": "Valid bio",
                                  "tags": []
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // --- Section D: Filmmaker profile PATCH ---

    @Test
    void profilePatchUpdatesOnlySuppliedFieldsAndRollsBackOnFailure() throws Exception {
        long miraId = createProfile("Mira Sen", "mira@example.test", "Original bio", "[\"documentary\", \"indie\"]");
        createProfile("Arjun Rao", "arjun@example.test", "Drama filmmaker", "[\"drama\"]");

        // Empty PATCH {} is a valid no-op
        mockMvc.perform(patch("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(miraId))
                .andExpect(jsonPath("$.name").value("Mira Sen"))
                .andExpect(jsonPath("$.email").value("mira@example.test"))
                .andExpect(jsonPath("$.bio").value("Original bio"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("documentary", "indie")));

        // Update name only (ignores unexpected id & internal *Present flags)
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
                                { "bio": "Ghost valid bio" }
                                """))
                .andExpect(status().isNotFound());
    }

    // --- Section E: Filmmaker profile tag search & pagination ---

    @Test
    void profileTagSearchIsExactCaseInsensitiveDistinctAndPaginated() throws Exception {
        long miraId = createProfile("Mira Sen", "mira@example.test", "Valid bio one", "[\"documentary\", \"DOCUMENTARY\"]");
        long devId = createProfile("Dev Kumar", "dev@example.test", "Valid bio two", "[\"Documentary\", \"indie\"]");
        long zaraId = createProfile("Zara Ali", "zara@example.test", "Valid bio three", "[\"documentary\"]");

        // Page 0, size 2 -> mira, dev (sorted by id asc), totalElements=3, totalPages=2
        mockMvc.perform(get("/api/profiles/search")
                        .param("tag", "  DoCuMeNtArY  ")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(miraId))
                .andExpect(jsonPath("$.content[1].id").value(devId))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        // Page 1, size 2 -> zara
        mockMvc.perform(get("/api/profiles/search")
                        .param("tag", "documentary")
                        .param("page", "1")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(zaraId))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));

        // Out-of-range page -> 200 with empty content and accurate totals
        mockMvc.perform(get("/api/profiles/search")
                        .param("tag", "documentary")
                        .param("page", "5")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        // No partial match, no match -> empty page with first=true, last=true
        mockMvc.perform(get("/api/profiles/search").param("tag", "doc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        // Missing, blank, oversized (>40 trimmed) tag -> 400
        mockMvc.perform(get("/api/profiles/search"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tag").exists());

        mockMvc.perform(get("/api/profiles/search").param("tag", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tag").exists());

        mockMvc.perform(get("/api/profiles/search").param("tag", "a".repeat(41)))
                .andExpect(status().isBadRequest());

        // Padded 40-char tag is valid
        mockMvc.perform(get("/api/profiles/search").param("tag", "  " + "a".repeat(40) + "  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    // --- Sections F, G, H, I, J, K: Film entry full lifecycle & pagination ---

    @Test
    void filmEntryCreateRetrievePutPatchSearchAndByOwner() throws Exception {
        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        long miraId = createProfile("Mira Sen", "mira@example.test", "Doc filmmaker", "[\"documentary\"]");
        long arjunId = createProfile("Arjun Rao", "arjun@example.test", "Drama filmmaker", "[\"drama\"]");

        // Owner with no films returns empty page
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", arjunId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        // Nonexistent owner returns 404
        mockMvc.perform(get("/api/listings/by-owner/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // Invalid ownerId -> 400
        mockMvc.perform(get("/api/listings/by-owner/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.ownerId").exists());

        long film1 = createEntry("Night Market", "Short documentary about an evening market", "[\"short-film\", \"SHORT-FILM\"]", miraId);
        long film2 = createEntry("Harbor Dawn", "Early morning at the docks", "[\"documentary\"]", miraId);
        long film3 = createEntry("Monsoon Train", "Journey through Western Ghats", "[\"drama\"]", arjunId);

        // Paginated findAll sorted by id ASC
        mockMvc.perform(get("/api/listings").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(film1))
                .andExpect(jsonPath("$.content[1].id").value(film2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        // Paginated by-owner excludes other owner
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", miraId).param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(film1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        // Retrieve returns ownerId and NOT nested owner entity
        mockMvc.perform(get("/api/listings/{id}", film1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerId").value(miraId))
                .andExpect(jsonPath("$.owner").doesNotExist());

        mockMvc.perform(get("/api/listings/99999"))
                .andExpect(status().isNotFound());

        // Tag search exact, mixed-case, distinct, paginated
        mockMvc.perform(get("/api/listings/search").param("tag", "Short-Film"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(film1))
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/listings/search").param("tag", "short"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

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
                                  "synopsis": "Bad owner synopsis",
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
                                { "title": "Valid Title", "synopsis": "Valid Synopsis", "tags": [], "ownerId": %d }
                                """.formatted(miraId)))
                .andExpect(status().isNotFound());

        // PATCH empty object {} is valid no-op
        mockMvc.perform(patch("/api/listings/{id}", film1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(film1))
                .andExpect(jsonPath("$.title").value("Night Market"));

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
                                { "title": "Ghost Film" }
                                """))
                .andExpect(status().isNotFound());

        assertEquals(3, entryRepository.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{ \"title\": \"\", \"synopsis\": \"Valid synopsis\", \"tags\": [], \"ownerId\": 1 }",
            "{ \"title\": \"A\", \"synopsis\": \"Valid synopsis\", \"tags\": [], \"ownerId\": 1 }",
            "{ \"title\": \"Valid Title\", \"synopsis\": \"\", \"tags\": [], \"ownerId\": 1 }",
            "{ \"title\": \"Valid Title\", \"synopsis\": \"1234\", \"tags\": [], \"ownerId\": 1 }",
            "{ \"title\": \"Valid Title\", \"synopsis\": \"Valid synopsis\", \"tags\": [\" \"], \"ownerId\": 1 }",
            "{ \"title\": \"Valid Title\", \"synopsis\": \"Valid synopsis\", \"tags\": [null], \"ownerId\": 1 }",
            "{ \"title\": \"Valid Title\", \"synopsis\": \"Valid synopsis\", \"ownerId\": 1 }",
            "{ \"title\": \"Valid Title\", \"synopsis\": \"Valid synopsis\", \"tags\": [] }",
            "{ \"title\": \"Valid Title\", \"synopsis\": \"Valid synopsis\", \"tags\": [], \"ownerId\": 0 }",
            "{ \"title\": \"Valid Title\", \"synopsis\": \"Valid synopsis\", \"tags\": [], \"ownerId\": -5 }",
            "{ \"title\": \"Valid Title\", \"synopsis\": \"Valid synopsis\", \"tags\": [], \"ownerId\": 1.5 }",
            "{ \"title\": \"Valid Title\", \"synopsis\": \"Valid synopsis\", \"tags\": [], \"ownerId\": 1.0 }"
    })
    void filmEntryCreateRejectsInvalidPayloads(String payload) throws Exception {
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void filmEntryCreateRejectsOversizedFieldsAndUnknownOwner() throws Exception {
        long miraId = createProfile("Mira Sen", "mira@example.test", "Valid bio", "[]");
        String long101 = "t".repeat(101);
        String long1001 = "s".repeat(1001);
        String long41 = "g".repeat(41);

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "%s", "synopsis": "Valid synopsis", "tags": [], "ownerId": %d }
                                """.formatted(long101, miraId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Valid Title", "synopsis": "%s", "tags": [], "ownerId": %d }
                                """.formatted(long1001, miraId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Valid Title", "synopsis": "Valid synopsis", "tags": ["%s"], "ownerId": %d }
                                """.formatted(long41, miraId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Orphan Film", "synopsis": "Valid synopsis", "tags": [], "ownerId": 99999 }
                                """))
                .andExpect(status().isNotFound());
    }

    // --- Section L: Pagination validation & general API behaviour ---

    @Test
    void invalidPaginationParametersReturnBadRequest() throws Exception {
        mockMvc.perform(get("/api/profiles").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.page").exists());

        mockMvc.perform(get("/api/profiles").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").exists());

        mockMvc.perform(get("/api/profiles").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").exists());

        mockMvc.perform(get("/api/listings").param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void malformedJsonWrongTypesAndFrameworkHttpStatusesArePreserved() throws Exception {
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ malformed json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors").isMap());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Valid Title", "synopsis": "Valid synopsis", "tags": [], "ownerId": "not-a-number" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // 405 Method Not Allowed preserved
        mockMvc.perform(delete("/api/profiles"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.path").value("/api/profiles"))
                .andExpect(jsonPath("$.errors").isMap());

        // 415 Unsupported Media Type preserved
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("plain text"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.path").value("/api/profiles"))
                .andExpect(jsonPath("$.errors").isMap());

        // 406 Not Acceptable preserved (no JSON body required when client rejects JSON)
        mockMvc.perform(get("/api/profiles")
                        .accept(MediaType.APPLICATION_XML))
                .andExpect(status().isNotAcceptable());
    }

    // --- Section M: Audit regression tests (field errors, large page offset, strict JSON types) ---

    @Test
    void serviceValidationErrorsIncludeFieldNames() throws Exception {
        long miraId = createProfile("Mira Sen", "mira@example.test", "Valid bio", "[\"documentary\"]");
        long filmId = createEntry("Night Market", "Valid synopsis for test", "[\"short-film\"]", miraId);

        // Explicit null email on PATCH -> errors.email
        mockMvc.perform(patch("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": null }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.email").exists());

        // Explicit null tags on PATCH (profile) -> errors.tags
        mockMvc.perform(patch("/api/profiles/{id}", miraId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tags": null }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tags").exists());

        // Explicit null title on PATCH -> errors.title
        mockMvc.perform(patch("/api/listings/{id}", filmId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": null }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists());

        // Explicit null tags on PATCH (listing) -> errors.tags
        mockMvc.perform(patch("/api/listings/{id}", filmId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tags": null }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tags").exists());

        // Oversized search tag (>40 trimmed) -> errors.tag
        mockMvc.perform(get("/api/profiles/search").param("tag", "a".repeat(41)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tag").exists());

        mockMvc.perform(get("/api/listings/search").param("tag", "a".repeat(41)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tag").exists());
    }

    @Test
    void extremelyLargePageIndexReturns200EmptyContentWithAccurateTotals() throws Exception {
        long miraId = createProfile("Mira Sen", "mira@example.test", "Valid bio", "[\"documentary\"]");
        createEntry("Night Market", "Valid synopsis for test", "[\"documentary\"]", miraId);

        String maxPage = String.valueOf(Integer.MAX_VALUE);

        mockMvc.perform(get("/api/profiles").param("page", maxPage).param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(Integer.MAX_VALUE))
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));

        mockMvc.perform(get("/api/profiles/search").param("tag", "documentary").param("page", maxPage).param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(Integer.MAX_VALUE))
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));

        mockMvc.perform(get("/api/listings").param("page", maxPage).param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(Integer.MAX_VALUE))
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));

        mockMvc.perform(get("/api/listings/search").param("tag", "documentary").param("page", maxPage).param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(Integer.MAX_VALUE))
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", miraId).param("page", maxPage).param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(Integer.MAX_VALUE))
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));

        // Boundary at exact Integer.MAX_VALUE offset (page=2147483647, size=1) across all 5 endpoints
        for (String[] req : new String[][]{
                {"/api/profiles", ""},
                {"/api/profiles/search", "documentary"},
                {"/api/listings", ""},
                {"/api/listings/search", "documentary"},
                {"/api/listings/by-owner/" + miraId, ""}
        }) {
            var builder = get(req[0]).param("page", maxPage).param("size", "1");
            if (!req[1].isEmpty()) {
                builder.param("tag", req[1]);
            }
            mockMvc.perform(builder)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(0)))
                    .andExpect(jsonPath("$.page").value(Integer.MAX_VALUE))
                    .andExpect(jsonPath("$.size").value(1))
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.totalPages").value(1))
                    .andExpect(jsonPath("$.first").value(false))
                    .andExpect(jsonPath("$.last").value(true));
        }

        // No-match case at page=2147483647, size=1 -> first=true and last=true
        mockMvc.perform(get("/api/profiles/search").param("tag", "nonexistent").param("page", maxPage).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        mockMvc.perform(get("/api/listings/search").param("tag", "nonexistent").param("page", maxPage).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void wrongJsonScalarTypesAreRejectedWithoutCoercion() throws Exception {
        long miraId = createProfile("Mira Sen", "mira@example.test", "Valid bio", "[\"documentary\"]");

        // Numeric filmmaker name -> 400
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": 12345, "email": "numname@example.test", "bio": "Valid bio", "tags": [] }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // Numeric tag element -> 400
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Mira Sen", "email": "numtag@example.test", "bio": "Valid bio", "tags": [123] }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // Numeric film title -> 400
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": 999, "synopsis": "Valid synopsis", "tags": [], "ownerId": %d }
                                """.formatted(miraId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // String ownerId -> 400
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Valid Title", "synopsis": "Valid synopsis", "tags": [], "ownerId": "%d" }
                                """.formatted(miraId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void phase3RemainingPaginationAndOverflowBoundaries() throws Exception {
        long p1 = createProfile("Maker One", "m1@example.test", "Valid bio one", "[\"documentary\", \"DOCUMENTARY\"]");
        long p2 = createProfile("Maker Two", "m2@example.test", "Valid bio two", "[\"drama\"]");
        long p3 = createProfile("Maker Three", "m3@example.test", "Valid bio three", "[\"documentary\"]");
        long p4 = createProfile("Maker Four", "m4@example.test", "Valid bio four", "[\"indie\"]");
        long p5 = createProfile("Maker Five", "m5@example.test", "Valid bio five", "[\"Documentary\"]");

        long e1 = createEntry("Film One", "Valid synopsis one", "[\"documentary\", \"DOCUMENTARY\"]", p1);
        createEntry("Film Two", "Valid synopsis two", "[\"drama\"]", p2);
        long e3 = createEntry("Film Three", "Valid synopsis three", "[\"documentary\"]", p1);
        long e4 = createEntry("Film Four", "Valid synopsis four", "[\"Documentary\"]", p3);

        // Numeric overflow on path ID and ownerId -> 400
        mockMvc.perform(get("/api/profiles/99999999999999999999999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Overflow", "synopsis": "Valid synopsis", "tags": [], "ownerId": 99999999999999999999999 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // Size=1 and size=100 accepted
        mockMvc.perform(get("/api/profiles").param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(5));

        mockMvc.perform(get("/api/profiles").param("page", "0").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.totalPages").value(1));

        // Very large out-of-range page -> 200 with empty content and accurate totals
        mockMvc.perform(get("/api/profiles").param("page", "999999").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(999999))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(1));

        // Mixed matching/non-matching tag-search pagination: filtering before pagination, distinct counts
        MvcResult pSearchRes = mockMvc.perform(get("/api/profiles/search")
                        .param("tag", "DOCUMENTARY").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(p1))
                .andExpect(jsonPath("$.content[1].id").value(p3))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andReturn();
        assertEquals(7, objectMapper.readTree(pSearchRes.getResponse().getContentAsString()).size());

        MvcResult pSearchLast = mockMvc.perform(get("/api/profiles/search")
                        .param("tag", "documentary").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(p5))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true))
                .andReturn();
        assertEquals(7, objectMapper.readTree(pSearchLast.getResponse().getContentAsString()).size());

        MvcResult eSearchRes = mockMvc.perform(get("/api/listings/search")
                        .param("tag", "DOCUMENTARY").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(e1))
                .andExpect(jsonPath("$.content[1].id").value(e3))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andReturn();
        assertEquals(7, objectMapper.readTree(eSearchRes.getResponse().getContentAsString()).size());

        MvcResult eSearchLast = mockMvc.perform(get("/api/listings/search")
                        .param("tag", "documentary").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(e4))
                .andReturn();
        assertEquals(7, objectMapper.readTree(eSearchLast.getResponse().getContentAsString()).size());

        // Exact 7-field check on remaining collection endpoints
        assertEquals(7, objectMapper.readTree(mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).size());
        assertEquals(7, objectMapper.readTree(mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).size());
        assertEquals(7, objectMapper.readTree(mockMvc.perform(get("/api/listings/by-owner/{ownerId}", p1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andReturn().getResponse().getContentAsString()).size());

        // Suppress unused variable warning check
        assertEquals(5, profileRepository.count());
        assertEquals(true, p2 > 0 && p4 > 0);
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
