package edu.sst.filmfestivalsubmissionportal.controller;

import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfileCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfilePageResponse;
import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfilePatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfileReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmmakerProfileResponse;
import edu.sst.filmfestivalsubmissionportal.service.FilmmakerProfileService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profiles")
@Validated
public class FilmmakerProfileController {

    private final FilmmakerProfileService profileService;

    public FilmmakerProfileController(FilmmakerProfileService profileService) {
        this.profileService = profileService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FilmmakerProfileResponse create(@Valid @RequestBody FilmmakerProfileCreateRequest request) {
        return profileService.create(request);
    }

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public FilmmakerProfilePageResponse findAll(
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Page must be 0 or greater") Integer page,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "Size must be between 1 and 100") @Max(value = 100, message = "Size must be between 1 and 100") Integer size) {
        return profileService.findAll(page, size);
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public FilmmakerProfileResponse findById(
            @PathVariable @Positive(message = "ID must be a positive number") Long id) {
        return profileService.findById(id);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public FilmmakerProfileResponse replace(
            @PathVariable @Positive(message = "ID must be a positive number") Long id,
            @Valid @RequestBody FilmmakerProfileReplaceRequest request) {
        return profileService.replace(id, request);
    }

    @PatchMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public FilmmakerProfileResponse patch(
            @PathVariable @Positive(message = "ID must be a positive number") Long id,
            @Valid @RequestBody FilmmakerProfilePatchRequest request) {
        return profileService.patch(id, request);
    }

    @GetMapping("/search")
    @ResponseStatus(HttpStatus.OK)
    public FilmmakerProfilePageResponse searchByTag(
            @RequestParam @NotBlank(message = "Search tag must not be blank") String tag,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Page must be 0 or greater") Integer page,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "Size must be between 1 and 100") @Max(value = 100, message = "Size must be between 1 and 100") Integer size) {
        return profileService.searchByTag(tag, page, size);
    }
}
