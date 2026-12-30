package edu.sst.filmfestivalsubmissionportal.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Set;

public class FilmEntryPatchRequest {

    // Presence flags are set inside each setter so omitted JSON keys stay distinct from explicit null.
    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;
    @JsonIgnore
    private boolean titlePresent;

    @Size(max = 2000, message = "Synopsis must not exceed 2000 characters")
    private String synopsis;
    @JsonIgnore
    private boolean synopsisPresent;

    private Set<@NotBlank(message = "Tag must not be blank") @Size(max = 255, message = "Tag must not exceed 255 characters") String> tags;
    @JsonIgnore
    private boolean tagsPresent;

    @Positive(message = "Owner ID must be a positive number")
    private Long ownerId;
    @JsonIgnore
    private boolean ownerIdPresent;

    public FilmEntryPatchRequest() {
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
        this.titlePresent = true;
    }

    public boolean isTitlePresent() {
        return titlePresent;
    }

    public String getSynopsis() {
        return synopsis;
    }

    public void setSynopsis(String synopsis) {
        this.synopsis = synopsis;
        this.synopsisPresent = true;
    }

    public boolean isSynopsisPresent() {
        return synopsisPresent;
    }

    public Set<String> getTags() {
        return tags;
    }

    public void setTags(Set<String> tags) {
        this.tags = tags;
        this.tagsPresent = true;
    }

    public boolean isTagsPresent() {
        return tagsPresent;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
        this.ownerIdPresent = true;
    }

    public boolean isOwnerIdPresent() {
        return ownerIdPresent;
    }
}
