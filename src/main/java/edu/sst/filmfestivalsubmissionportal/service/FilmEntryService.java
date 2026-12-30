package edu.sst.filmfestivalsubmissionportal.service;

import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryPageResponse;
import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryPatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryResponse;
import edu.sst.filmfestivalsubmissionportal.entity.FilmEntry;
import edu.sst.filmfestivalsubmissionportal.entity.FilmmakerProfile;
import edu.sst.filmfestivalsubmissionportal.exception.FilmEntryNotFoundException;
import edu.sst.filmfestivalsubmissionportal.exception.FilmmakerProfileNotFoundException;
import edu.sst.filmfestivalsubmissionportal.exception.InvalidRequestException;
import edu.sst.filmfestivalsubmissionportal.repository.FilmEntryRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmmakerProfileRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class FilmEntryService {

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.ASC, "id");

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
                requireText(request.getTitle(), "title", 2, 100),
                requireText(request.getSynopsis(), "synopsis", 5, 1000),
                normalizeTags(request.getTags()),
                owner
        );

        return toResponse(entryRepository.saveAndFlush(entry));
    }

    @Transactional(readOnly = true)
    public FilmEntryPageResponse findAll(int page, int size) {
        validatePageParams(page, size);
        if (isOffsetBeyondIntMax(page, size)) {
            return emptyOutOfRangePage(page, size, entryRepository.count());
        }
        Pageable pageable = PageRequest.of(page, size, DEFAULT_SORT);
        return toPageResponse(entryRepository.findAll(pageable));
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

        entry.setTitle(requireText(request.getTitle(), "title", 2, 100));
        entry.setSynopsis(requireText(request.getSynopsis(), "synopsis", 5, 1000));
        entry.setTags(normalizeTags(request.getTags()));
        entry.setOwner(owner);

        return toResponse(entryRepository.saveAndFlush(entry));
    }

    @Transactional
    public FilmEntryResponse patch(Long id, FilmEntryPatchRequest request) {
        FilmEntry entry = getEntryOrThrow(id);

        if (request.isTitlePresent()) {
            entry.setTitle(requireText(request.getTitle(), "title", 2, 100));
        }

        if (request.isSynopsisPresent()) {
            entry.setSynopsis(requireText(request.getSynopsis(), "synopsis", 5, 1000));
        }

        if (request.isTagsPresent()) {
            if (request.getTags() == null) {
                throw new InvalidRequestException(
                        "Field 'tags' must not be null",
                        Map.of("tags", "Tags must not be null"));
            }
            entry.setTags(normalizeTags(request.getTags()));
        }

        if (request.isOwnerIdPresent()) {
            if (request.getOwnerId() == null) {
                throw new InvalidRequestException(
                        "Field 'ownerId' must not be null",
                        Map.of("ownerId", "Owner ID must not be null"));
            }
            entry.setOwner(getOwnerOrThrow(request.getOwnerId()));
        }

        return toResponse(entryRepository.saveAndFlush(entry));
    }

    @Transactional(readOnly = true)
    public FilmEntryPageResponse searchByTag(String tag, int page, int size) {
        String trimmedTag = requireSearchTag(tag);
        validatePageParams(page, size);
        if (isOffsetBeyondIntMax(page, size)) {
            return emptyOutOfRangePage(page, size, entryRepository.countDistinctByTag(trimmedTag));
        }
        Pageable pageable = PageRequest.of(page, size, DEFAULT_SORT);
        return toPageResponse(entryRepository.findDistinctByTag(trimmedTag, pageable));
    }

    // Verify the owner exists first so unknown IDs return 404 instead of an empty page.
    @Transactional(readOnly = true)
    public FilmEntryPageResponse findByOwnerId(Long ownerId, int page, int size) {
        getOwnerOrThrow(ownerId);
        validatePageParams(page, size);
        if (isOffsetBeyondIntMax(page, size)) {
            return emptyOutOfRangePage(page, size, entryRepository.countByOwner_Id(ownerId));
        }
        Pageable pageable = PageRequest.of(page, size, DEFAULT_SORT);
        return toPageResponse(entryRepository.findByOwner_Id(ownerId, pageable));
    }

    private FilmEntry getEntryOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException(
                    "Film entry ID must be a positive number",
                    Map.of("id", "ID must be a positive number"));
        }
        return entryRepository.findById(id)
                .orElseThrow(() -> new FilmEntryNotFoundException(
                        "Film entry not found with id: " + id));
    }

    private FilmmakerProfile getOwnerOrThrow(Long ownerId) {
        if (ownerId == null || ownerId <= 0) {
            throw new InvalidRequestException(
                    "Field 'ownerId' must be a positive number",
                    Map.of("ownerId", "Owner ID must be a positive number"));
        }
        return profileRepository.findById(ownerId)
                .orElseThrow(() -> new FilmmakerProfileNotFoundException(
                        "Filmmaker profile not found with id: " + ownerId));
    }

    private void validatePageParams(int page, int size) {
        if (page < 0) {
            throw new InvalidRequestException(
                    "Page must be 0 or greater",
                    Map.of("page", "Page must be 0 or greater"));
        }
        if (size < 1 || size > 100) {
            throw new InvalidRequestException(
                    "Size must be between 1 and 100",
                    Map.of("size", "Size must be between 1 and 100"));
        }
    }

    private boolean isOffsetBeyondIntMax(int page, int size) {
        return (long) page * (long) size >= Integer.MAX_VALUE;
    }

    private FilmEntryPageResponse emptyOutOfRangePage(int page, int size, long totalElements) {
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        boolean isEmpty = totalElements == 0;
        return new FilmEntryPageResponse(
                List.of(),
                page,
                size,
                totalElements,
                totalPages,
                isEmpty,
                true
        );
    }

    private String requireSearchTag(String tag) {
        if (tag == null) {
            throw new InvalidRequestException(
                    "Search tag must not be null",
                    Map.of("tag", "Search tag must not be null"));
        }
        String trimmed = tag.trim();
        if (trimmed.isEmpty()) {
            throw new InvalidRequestException(
                    "Search tag must not be blank",
                    Map.of("tag", "Search tag must not be blank"));
        }
        if (trimmed.length() > 40) {
            throw new InvalidRequestException(
                    "Search tag must be between 1 and 40 characters",
                    Map.of("tag", "Search tag must be between 1 and 40 characters"));
        }
        return trimmed;
    }

    private String requireText(String value, String fieldName, int minLength, int maxLength) {
        if (value == null) {
            String message = "Field '" + fieldName + "' must not be null";
            throw new InvalidRequestException(message, Map.of(fieldName, message));
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            String message = "Field '" + fieldName + "' must not be blank";
            throw new InvalidRequestException(message, Map.of(fieldName, message));
        }
        if (trimmed.length() < minLength || trimmed.length() > maxLength) {
            String message = "Field '" + fieldName + "' must be between " + minLength + " and " + maxLength + " characters";
            throw new InvalidRequestException(message, Map.of(fieldName, message));
        }
        return trimmed;
    }

    private Set<String> normalizeTags(List<String> tags) {
        if (tags == null) {
            throw new InvalidRequestException(
                    "Field 'tags' must not be null",
                    Map.of("tags", "Tags must not be null"));
        }
        if (tags.size() > 10) {
            throw new InvalidRequestException(
                    "Field 'tags' must contain at most 10 items",
                    Map.of("tags", "Tags must contain at most 10 items"));
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (int i = 0; i < tags.size(); i++) {
            String tag = tags.get(i);
            if (tag == null || tag.isBlank()) {
                throw new InvalidRequestException(
                        "Tags must not contain null or blank values",
                        Map.of("tags[" + i + "]", "Tag must not be blank"));
            }
            String trimmed = tag.trim();
            if (trimmed.length() > 40) {
                throw new InvalidRequestException(
                        "Each tag must be between 1 and 40 characters",
                        Map.of("tags[" + i + "]", "Tag must be between 1 and 40 characters"));
            }
            normalized.add(trimmed);
        }
        return normalized;
    }

    private FilmEntryPageResponse toPageResponse(Page<FilmEntry> pageData) {
        List<FilmEntryResponse> content = pageData.getContent().stream()
                .map(this::toResponse)
                .toList();
        boolean isEmptyResult = pageData.getTotalElements() == 0;
        return new FilmEntryPageResponse(
                content,
                pageData.getNumber(),
                pageData.getSize(),
                pageData.getTotalElements(),
                pageData.getTotalPages(),
                isEmptyResult || pageData.isFirst(),
                isEmptyResult || pageData.isLast()
        );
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
