package edu.sst.filmfestivalsubmissionportal.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

public class FilmmakerProfilePatchRequest {

    // Presence flags are set inside each setter so omitted JSON keys stay distinct from explicit null.
    @Size(max = 255, message = "Name must not exceed 255 characters")
    private String name;
    @JsonIgnore
    private boolean namePresent;

    @Email(message = "Email must be valid")
    @Size(max = 255, message = "Email must not exceed 255 characters")
    private String email;
    @JsonIgnore
    private boolean emailPresent;

    @Size(max = 1000, message = "Bio must not exceed 1000 characters")
    private String bio;
    @JsonIgnore
    private boolean bioPresent;

    private Set<@NotBlank(message = "Tag must not be blank") @Size(max = 255, message = "Tag must not exceed 255 characters") String> tags;
    @JsonIgnore
    private boolean tagsPresent;

    public FilmmakerProfilePatchRequest() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
        this.namePresent = true;
    }

    public boolean isNamePresent() {
        return namePresent;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
        this.emailPresent = true;
    }

    public boolean isEmailPresent() {
        return emailPresent;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
        this.bioPresent = true;
    }

    public boolean isBioPresent() {
        return bioPresent;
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
}
