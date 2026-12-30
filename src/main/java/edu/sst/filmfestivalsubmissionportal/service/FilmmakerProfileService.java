package edu.sst.filmfestivalsubmissionportal.service;

import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfileCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfilePageResponse;
import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfilePatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfileReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfileResponse;
import edu.sst.filmfestivalsubmissionportal.entity.FilmmakerProfile;
import edu.sst.filmfestivalsubmissionportal.exception.DuplicateFilmmakerProfileEmailException;
import edu.sst.filmfestivalsubmissionportal.exception.FilmmakerProfileNotFoundException;
import edu.sst.filmfestivalsubmissionportal.exception.InvalidRequestException;
import edu.sst.filmfestivalsubmissionportal.repository.FilmmakerProfileRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class FilmmakerProfileService {

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.ASC, "id");

    private final FilmmakerProfileRepository profileRepository;

    public FilmmakerProfileService(FilmmakerProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    @Transactional
    public FilmmakerProfileResponse create(FilmmakerProfileCreateRequest request) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        ensureEmailAvailable(normalizedEmail, null);

        FilmmakerProfile profile = new FilmmakerProfile(
                requireText(request.getName(), "name", 2, 100),
                normalizedEmail,
                requireText(request.getBio(), "bio", 5, 1000),
                normalizeTags(request.getTags())
        );

        return toResponse(saveProfile(profile));
    }

    @Transactional(readOnly = true)
    public FilmmakerProfilePageResponse findAll(int page, int size) {
        validatePageParams(page, size);
        if (isOffsetBeyondIntMax(page, size)) {
            return emptyOutOfRangePage(page, size, profileRepository.count());
        }
        Pageable pageable = PageRequest.of(page, size, DEFAULT_SORT);
        return toPageResponse(profileRepository.findAll(pageable));
    }

    @Transactional(readOnly = true)
    public FilmmakerProfileResponse findById(Long id) {
        FilmmakerProfile profile = getProfileOrThrow(id);
        return toResponse(profile);
    }

    @Transactional
    public FilmmakerProfileResponse replace(Long id, FilmmakerProfileReplaceRequest request) {
        FilmmakerProfile profile = getProfileOrThrow(id);
        String normalizedEmail = normalizeEmail(request.getEmail());
        ensureEmailAvailable(normalizedEmail, profile.getId());

        profile.setName(requireText(request.getName(), "name", 2, 100));
        profile.setEmail(normalizedEmail);
        profile.setBio(requireText(request.getBio(), "bio", 5, 1000));
        profile.setTags(normalizeTags(request.getTags()));

        return toResponse(saveProfile(profile));
    }

    @Transactional
    public FilmmakerProfileResponse patch(Long id, FilmmakerProfilePatchRequest request) {
        FilmmakerProfile profile = getProfileOrThrow(id);

        if (request.isNamePresent()) {
            profile.setName(requireText(request.getName(), "name", 2, 100));
        }

        if (request.isEmailPresent()) {
            if (request.getEmail() == null) {
                throw new InvalidRequestException(
                        "Field 'email' must not be null",
                        Map.of("email", "Email must not be null"));
            }
            String normalizedEmail = normalizeEmail(request.getEmail());
            ensureEmailAvailable(normalizedEmail, profile.getId());
            profile.setEmail(normalizedEmail);
        }

        if (request.isBioPresent()) {
            profile.setBio(requireText(request.getBio(), "bio", 5, 1000));
        }

        if (request.isTagsPresent()) {
            if (request.getTags() == null) {
                throw new InvalidRequestException(
                        "Field 'tags' must not be null",
                        Map.of("tags", "Tags must not be null"));
            }
            profile.setTags(normalizeTags(request.getTags()));
        }

        return toResponse(saveProfile(profile));
    }

    @Transactional(readOnly = true)
    public FilmmakerProfilePageResponse searchByTag(String tag, int page, int size) {
        String trimmedTag = requireSearchTag(tag);
        validatePageParams(page, size);
        if (isOffsetBeyondIntMax(page, size)) {
            return emptyOutOfRangePage(page, size, profileRepository.countDistinctByTag(trimmedTag));
        }
        Pageable pageable = PageRequest.of(page, size, DEFAULT_SORT);
        return toPageResponse(profileRepository.findDistinctByTag(trimmedTag, pageable));
    }

    private FilmmakerProfile getProfileOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException(
                    "Profile ID must be a positive number",
                    Map.of("id", "ID must be a positive number"));
        }
        return profileRepository.findById(id)
                .orElseThrow(() -> new FilmmakerProfileNotFoundException(
                        "Filmmaker profile not found with id: " + id));
    }

    // Excludes the current profile ID so updating without changing email does not trigger a false conflict.
    private void ensureEmailAvailable(String normalizedEmail, Long currentProfileId) {
        Optional<FilmmakerProfile> existing = profileRepository.findByEmailIgnoreCase(normalizedEmail);
        if (existing.isPresent() && !existing.get().getId().equals(currentProfileId)) {
            throw new DuplicateFilmmakerProfileEmailException(
                    "Contact email is already in use: " + normalizedEmail);
        }
    }

    private FilmmakerProfile saveProfile(FilmmakerProfile profile) {
        try {
            return profileRepository.saveAndFlush(profile);
        } catch (DataIntegrityViolationException ex) {
            if (isDuplicateEmailViolation(ex)) {
                throw new DuplicateFilmmakerProfileEmailException(
                        "Contact email is already in use: " + profile.getEmail());
            }
            throw ex;
        }
    }

    private boolean isDuplicateEmailViolation(DataIntegrityViolationException ex) {
        Throwable cause = ex;
        while (cause != null) {
            String msg = cause.getMessage();
            if (msg != null) {
                String lower = msg.toLowerCase(Locale.ROOT);
                if ((lower.contains("23505") || lower.contains("unique")) && lower.contains("email")) {
                    return true;
                }
            }
            cause = cause.getCause();
        }
        return false;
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

    private FilmmakerProfilePageResponse emptyOutOfRangePage(int page, int size, long totalElements) {
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        boolean isEmpty = totalElements == 0;
        return new FilmmakerProfilePageResponse(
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

    private String normalizeEmail(String email) {
        return requireText(email, "email", 1, 254).toLowerCase(Locale.ROOT);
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

    private FilmmakerProfilePageResponse toPageResponse(Page<FilmmakerProfile> pageData) {
        List<FilmmakerProfileResponse> content = pageData.getContent().stream()
                .map(this::toResponse)
                .toList();
        boolean isEmptyResult = pageData.getTotalElements() == 0;
        return new FilmmakerProfilePageResponse(
                content,
                pageData.getNumber(),
                pageData.getSize(),
                pageData.getTotalElements(),
                pageData.getTotalPages(),
                isEmptyResult || pageData.isFirst(),
                isEmptyResult || pageData.isLast()
        );
    }

    private FilmmakerProfileResponse toResponse(FilmmakerProfile profile) {
        return new FilmmakerProfileResponse(
                profile.getId(),
                profile.getName(),
                profile.getEmail(),
                profile.getBio(),
                new LinkedHashSet<>(profile.getTags())
        );
    }
}
