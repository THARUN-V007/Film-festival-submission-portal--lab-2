package edu.sst.filmfestivalsubmissionportal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.LinkedHashSet;
import java.util.Set;

public class FilmEntryCreateRequest {

    @NotBlank(message = "Title must not be blank")
    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    @NotBlank(message = "Synopsis must not be blank")
    @Size(max = 2000, message = "Synopsis must not exceed 2000 characters")
    private String synopsis;

    @NotNull(message = "Tags must not be null")
    private Set<@NotBlank(message = "Tag must not be blank") @Size(max = 255, message = "Tag must not exceed 255 characters") String> tags = new LinkedHashSet<>();

    @NotNull(message = "Owner ID must not be null")
    @Positive(message = "Owner ID must be a positive number")
    private Long ownerId;

    public FilmEntryCreateRequest() {
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSynopsis() {
        return synopsis;
    }

    public void setSynopsis(String synopsis) {
        this.synopsis = synopsis;
    }

    public Set<String> getTags() {
        return tags;
    }

    public void setTags(Set<String> tags) {
        this.tags = tags;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }
}
