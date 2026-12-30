package edu.sst.filmfestivalsubmissionportal.service;

import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryPatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryResponse;
import edu.sst.filmfestivalsubmissionportal.entity.FilmEntry;
import edu.sst.filmfestivalsubmissionportal.entity.FilmmakerProfile;
import edu.sst.filmfestivalsubmissionportal.repository.FilmEntryRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmmakerProfileRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class FilmEntryService {

    private final FilmEntryRepository entryRepository;
    private final FilmmakerProfileRepository profileRepository;

    public FilmEntryService(FilmEntryRepository entryRepository, FilmmakerProfileRepository profileRepository) {
        this.entryRepository = entryRepository;
        this.profileRepository = profileRepository;
    }

    @Transactional
    public FilmEntryResponse create(FilmEntryCreateRequest request) {
        FilmmakerProfile owner = getOwnerOrThrow(request.getOwnerId());

        FilmEntry entry = new FilmEntry(
                requireNonBlank(request.getTitle(), "title"),
                requireNonBlank(request.getSynopsis(), "synopsis"),
                normalizeTags(request.getTags()),
                owner
        );

        return toResponse(entryRepository.saveAndFlush(entry));
    }

    @Transactional(readOnly = true)
    public List<FilmEntryResponse> findAll() {
        return entryRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public FilmEntryResponse findById(Long id) {
        FilmEntry entry = getEntryOrThrow(id);
        return toResponse(entry);
    }

    @Transactional
    public FilmEntryResponse replace(Long id, FilmEntryReplaceRequest request) {
        FilmEntry entry = getEntryOrThrow(id);
        FilmmakerProfile owner = getOwnerOrThrow(request.getOwnerId());

        entry.setTitle(requireNonBlank(request.getTitle(), "title"));
        entry.setSynopsis(requireNonBlank(request.getSynopsis(), "synopsis"));
        entry.setTags(normalizeTags(request.getTags()));
        entry.setOwner(owner);

        return toResponse(entryRepository.saveAndFlush(entry));
    }

    @Transactional
    public FilmEntryResponse patch(Long id, FilmEntryPatchRequest request) {
        FilmEntry entry = getEntryOrThrow(id);

        if (request.isTitlePresent()) {
            entry.setTitle(requireNonBlank(request.getTitle(), "title"));
        }

        if (request.isSynopsisPresent()) {
            entry.setSynopsis(requireNonBlank(request.getSynopsis(), "synopsis"));
        }

        if (request.isTagsPresent()) {
            if (request.getTags() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field 'tags' must not be null");
            }
            entry.setTags(normalizeTags(request.getTags()));
        }

        if (request.isOwnerIdPresent()) {
            if (request.getOwnerId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field 'ownerId' must not be null");
            }
            entry.setOwner(getOwnerOrThrow(request.getOwnerId()));
        }

        return toResponse(entryRepository.saveAndFlush(entry));
    }

    @Transactional(readOnly = true)
    public List<FilmEntryResponse> searchByTag(String tag) {
        if (tag == null || tag.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search tag must not be blank");
        }
        return entryRepository.findDistinctByTag(tag.trim()).stream()
                .map(this::toResponse)
                .toList();
    }

    // Verify the owner exists first so unknown IDs return 404 instead of an empty list.
    @Transactional(readOnly = true)
    public List<FilmEntryResponse> findByOwnerId(Long ownerId) {
        getOwnerOrThrow(ownerId);
        return entryRepository.findByOwner_Id(ownerId).stream()
                .map(this::toResponse)
                .toList();
    }

    private FilmEntry getEntryOrThrow(Long id) {
        return entryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Film entry not found with id: " + id));
    }

    private FilmmakerProfile getOwnerOrThrow(Long ownerId) {
        if (ownerId == null || ownerId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field 'ownerId' must be a positive number");
        }
        return profileRepository.findById(ownerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Filmmaker profile not found with id: " + ownerId));
    }

    private String requireNonBlank(String value, String fieldName) {
        if (value == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field '" + fieldName + "' must not be null");
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field '" + fieldName + "' must not be blank");
        }
        return trimmed;
    }

    private Set<String> normalizeTags(Set<String> tags) {
        if (tags == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field 'tags' must not be null");
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String tag : tags) {
            if (tag == null || tag.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tags must not contain null or blank values");
            }
            normalized.add(tag.trim());
        }
        return normalized;
    }

    private FilmEntryResponse toResponse(FilmEntry entry) {
        return new FilmEntryResponse(
                entry.getId(),
                entry.getTitle(),
                entry.getSynopsis(),
                new LinkedHashSet<>(entry.getTags()),
                entry.getOwner().getId()
        );
    }
}
