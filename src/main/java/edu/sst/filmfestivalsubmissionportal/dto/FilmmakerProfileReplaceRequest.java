package edu.sst.filmfestivalsubmissionportal.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

public class FilmmakerProfileReplaceRequest {

    @NotBlank(message = "Name must not be blank")
    @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters")
    private String name;

    @NotBlank(message = "Email must not be blank")
    @Email(message = "Email must be valid")
    @Size(max = 254, message = "Email must not exceed 254 characters")
    private String email;

    @NotBlank(message = "Bio must not be blank")
    @Size(min = 5, max = 1000, message = "Bio must be between 5 and 1000 characters")
    private String bio;

    @NotNull(message = "Tags must not be null")
    @Size(max = 10, message = "Tags must contain at most 10 items")
    private List<@NotBlank(message = "Tag must not be blank") @Size(min = 1, max = 40, message = "Tag must be between 1 and 40 characters") String> tags;

    public FilmmakerProfileReplaceRequest() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? null : name.trim();
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email == null ? null : email.trim();
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio == null ? null : bio.trim();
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
}
