package edu.sst.filmfestivalsubmissionportal.controller;

import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryPageResponse;
import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryPatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.dto.FilmEntryResponse;
import edu.sst.filmfestivalsubmissionportal.service.FilmEntryService;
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
@RequestMapping("/api/listings")
@Validated
public class FilmEntryController {

    private final FilmEntryService entryService;

    public FilmEntryController(FilmEntryService entryService) {
        this.entryService = entryService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FilmEntryResponse create(@Valid @RequestBody FilmEntryCreateRequest request) {
        return entryService.create(request);
    }

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public FilmEntryPageResponse findAll(
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Page must be 0 or greater") Integer page,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "Size must be between 1 and 100") @Max(value = 100, message = "Size must be between 1 and 100") Integer size) {
        return entryService.findAll(page, size);
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public FilmEntryResponse findById(
            @PathVariable @Positive(message = "ID must be a positive number") Long id) {
        return entryService.findById(id);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public FilmEntryResponse replace(
            @PathVariable @Positive(message = "ID must be a positive number") Long id,
            @Valid @RequestBody FilmEntryReplaceRequest request) {
        return entryService.replace(id, request);
    }

    @PatchMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public FilmEntryResponse patch(
            @PathVariable @Positive(message = "ID must be a positive number") Long id,
            @Valid @RequestBody FilmEntryPatchRequest request) {
        return entryService.patch(id, request);
    }

    @GetMapping("/search")
    @ResponseStatus(HttpStatus.OK)
    public FilmEntryPageResponse searchByTag(
            @RequestParam @NotBlank(message = "Search tag must not be blank") String tag,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Page must be 0 or greater") Integer page,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "Size must be between 1 and 100") @Max(value = 100, message = "Size must be between 1 and 100") Integer size) {
        return entryService.searchByTag(tag, page, size);
    }

    @GetMapping("/by-owner/{ownerId}")
    @ResponseStatus(HttpStatus.OK)
    public FilmEntryPageResponse findByOwnerId(
            @PathVariable @Positive(message = "Owner ID must be a positive number") Long ownerId,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Page must be 0 or greater") Integer page,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "Size must be between 1 and 100") @Max(value = 100, message = "Size must be between 1 and 100") Integer size) {
        return entryService.findByOwnerId(ownerId, page, size);
    }
}
