package edu.sst.filmfestivalsubmissionportal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

public class FilmEntryReplaceRequest {

    @NotBlank(message = "Title must not be blank")
    @Size(min = 2, max = 100, message = "Title must be between 2 and 100 characters")
    private String title;

    @NotBlank(message = "Synopsis must not be blank")
    @Size(min = 5, max = 1000, message = "Synopsis must be between 5 and 1000 characters")
    private String synopsis;

    @NotNull(message = "Tags must not be null")
    @Size(max = 10, message = "Tags must contain at most 10 items")
    private List<@NotBlank(message = "Tag must not be blank") @Size(min = 1, max = 40, message = "Tag must be between 1 and 40 characters") String> tags;

    @NotNull(message = "Owner ID must not be null")
    @Positive(message = "Owner ID must be a positive number")
    private Long ownerId;

    public FilmEntryReplaceRequest() {
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title == null ? null : title.trim();
    }

    public String getSynopsis() {
        return synopsis;
    }

    public void setSynopsis(String synopsis) {
        this.synopsis = synopsis == null ? null : synopsis.trim();
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        if (tags == null) {
            this.tags = null;
            return;
        }
        List<String> trimmed = new ArrayList<>(tags.size());
        for (String tag : tags) {
            trimmed.add(tag == null ? null : tag.trim());
        }
        this.tags = trimmed;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }
}
