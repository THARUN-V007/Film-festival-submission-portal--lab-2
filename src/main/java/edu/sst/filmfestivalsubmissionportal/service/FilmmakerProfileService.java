package edu.sst.filmfestivalsubmissionportal.service;

import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfileCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfilePatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfileReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfileResponse;
import edu.sst.filmfestivalsubmissionportal.entity.FilmmakerProfile;
import edu.sst.filmfestivalsubmissionportal.repository.FilmmakerProfileRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class FilmmakerProfileService {

    private final FilmmakerProfileRepository profileRepository;

    public FilmmakerProfileService(FilmmakerProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    @Transactional
    public FilmmakerProfileResponse create(FilmmakerProfileCreateRequest request) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        ensureEmailAvailable(normalizedEmail, null);

        FilmmakerProfile profile = new FilmmakerProfile(
                requireNonBlank(request.getName(), "name"),
                normalizedEmail,
                requireNonBlank(request.getBio(), "bio"),
                normalizeTags(request.getTags())
        );

        return toResponse(saveProfile(profile));
    }

    @Transactional(readOnly = true)
    public List<FilmmakerProfileResponse> findAll() {
        return profileRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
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

        profile.setName(requireNonBlank(request.getName(), "name"));
        profile.setEmail(normalizedEmail);
        profile.setBio(requireNonBlank(request.getBio(), "bio"));
        profile.setTags(normalizeTags(request.getTags()));

        return toResponse(saveProfile(profile));
    }

    @Transactional
    public FilmmakerProfileResponse patch(Long id, FilmmakerProfilePatchRequest request) {
        FilmmakerProfile profile = getProfileOrThrow(id);

        if (request.isNamePresent()) {
            profile.setName(requireNonBlank(request.getName(), "name"));
        }

        if (request.isEmailPresent()) {
            if (request.getEmail() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field 'email' must not be null");
            }
            String normalizedEmail = normalizeEmail(request.getEmail());
            ensureEmailAvailable(normalizedEmail, profile.getId());
            profile.setEmail(normalizedEmail);
        }

        if (request.isBioPresent()) {
            profile.setBio(requireNonBlank(request.getBio(), "bio"));
        }

        if (request.isTagsPresent()) {
            if (request.getTags() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field 'tags' must not be null");
            }
            profile.setTags(normalizeTags(request.getTags()));
        }

        return toResponse(saveProfile(profile));
    }

    @Transactional(readOnly = true)
    public List<FilmmakerProfileResponse> searchByTag(String tag) {
        if (tag == null || tag.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search tag must not be blank");
        }
        return profileRepository.findDistinctByTag(tag.trim()).stream()
                .map(this::toResponse)
                .toList();
    }

    private FilmmakerProfile getProfileOrThrow(Long id) {
        return profileRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Filmmaker profile not found with id: " + id));
    }

    // Excludes the current profile ID so updating without changing email does not trigger a false conflict.
    private void ensureEmailAvailable(String normalizedEmail, Long currentProfileId) {
        Optional<FilmmakerProfile> existing = profileRepository.findByEmailIgnoreCase(normalizedEmail);
        if (existing.isPresent() && !existing.get().getId().equals(currentProfileId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Contact email is already in use: " + normalizedEmail);
        }
    }

    private FilmmakerProfile saveProfile(FilmmakerProfile profile) {
        try {
            return profileRepository.saveAndFlush(profile);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Contact email is already in use: " + profile.getEmail());
        }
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

    private String normalizeEmail(String email) {
        return requireNonBlank(email, "email").toLowerCase(Locale.ROOT);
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
