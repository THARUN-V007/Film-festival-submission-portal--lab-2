package edu.sst.filmfestivalsubmissionportal;

import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryPageResponse;
import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfileCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfileResponse;
import edu.sst.filmfestivalsubmissionportal.service.FilmEntryService;
import edu.sst.filmfestivalsubmissionportal.service.FilmmakerProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FilePersistenceVerificationTest {

    @Test
    void recordsSurviveGracefulContextCloseAndReopen() throws Exception {
        Path tempDbDir = Path.of("target", "phase5-persist-db").toAbsolutePath();
        if (Files.exists(tempDbDir)) {
            try (Stream<Path> paths = Files.walk(tempDbDir)) {
                paths.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        String jdbcUrl = "jdbc:h2:file:" + tempDbDir.resolve("filmfest").toString().replace("\\", "/");

        Long miraId;
        Long film1Id;
        Long film2Id;

        // Context 1: create profile and two films, then close gracefully
        try (ConfigurableApplicationContext ctx1 = new SpringApplicationBuilder(
                FilmFestivalSubmissionPortalApplication.class)
                .web(WebApplicationType.NONE)
                .run(
                        "--spring.datasource.url=" + jdbcUrl,
                        "--spring.jpa.hibernate.ddl-auto=update",
                        "--spring.jpa.open-in-view=false"
                )) {

            FilmmakerProfileService profileService = ctx1.getBean(FilmmakerProfileService.class);
            FilmEntryService entryService = ctx1.getBean(FilmEntryService.class);

            FilmmakerProfileCreateRequest profileReq = new FilmmakerProfileCreateRequest();
            profileReq.setName("Mira Sen");
            profileReq.setEmail("mira@example.test");
            profileReq.setBio("Independent documentary filmmaker");
            profileReq.setTags(List.of("documentary"));
            FilmmakerProfileResponse createdProfile = profileService.create(profileReq);
            miraId = createdProfile.getId();

            FilmEntryCreateRequest film1Req = new FilmEntryCreateRequest();
            film1Req.setTitle("Night Market");
            film1Req.setSynopsis("Short documentary about an evening market");
            film1Req.setTags(List.of("short-film"));
            film1Req.setOwnerId(miraId);
            film1Id = entryService.create(film1Req).getId();

            FilmEntryCreateRequest film2Req = new FilmEntryCreateRequest();
            film2Req.setTitle("Harbor Dawn");
            film2Req.setSynopsis("Morning documentary at the docks");
            film2Req.setTags(List.of("documentary"));
            film2Req.setOwnerId(miraId);
            film2Id = entryService.create(film2Req).getId();
        }

        assertTrue(Files.exists(tempDbDir.resolve("filmfest.mv.db")));

        // Context 2: reopen same file-based H2 DB and verify all records survived
        try (ConfigurableApplicationContext ctx2 = new SpringApplicationBuilder(
                FilmFestivalSubmissionPortalApplication.class)
                .web(WebApplicationType.NONE)
                .run(
                        "--spring.datasource.url=" + jdbcUrl,
                        "--spring.jpa.hibernate.ddl-auto=update",
                        "--spring.jpa.open-in-view=false"
                )) {

            FilmmakerProfileService profileService = ctx2.getBean(FilmmakerProfileService.class);
            FilmEntryService entryService = ctx2.getBean(FilmEntryService.class);

            FilmmakerProfileResponse reloadedProfile = profileService.findById(miraId);
            assertEquals(miraId, reloadedProfile.getId());
            assertEquals("Mira Sen", reloadedProfile.getName());
            assertEquals("mira@example.test", reloadedProfile.getEmail());
            assertEquals("Independent documentary filmmaker", reloadedProfile.getBio());
            assertEquals(Set.of("documentary"), reloadedProfile.getTags());

            FilmEntryPageResponse reloadedEntries = entryService.findByOwnerId(miraId, 0, 10);
            assertEquals(2, reloadedEntries.getTotalElements());
            assertEquals(2, reloadedEntries.getContent().size());
            assertEquals(film1Id, entryService.findById(film1Id).getId());
            assertEquals("Night Market", entryService.findById(film1Id).getTitle());
            assertEquals(Set.of("short-film"), entryService.findById(film1Id).getTags());
            assertEquals(miraId, entryService.findById(film1Id).getOwnerId());
            assertEquals(film2Id, entryService.findById(film2Id).getId());
            assertEquals("Harbor Dawn", entryService.findById(film2Id).getTitle());
            assertEquals(Set.of("documentary"), entryService.findById(film2Id).getTags());
            assertEquals(miraId, entryService.findById(film2Id).getOwnerId());
        }
    }
}
