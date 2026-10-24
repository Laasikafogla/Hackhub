package com.hackhub.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class TeamUpdateDto {

    @NotBlank(message = "Team name is required")
    @Size(min = 2, max = 100, message = "Team name must be between 2 and 100 characters")
    private String name;

    @NotBlank(message = "Project title is required")
    @Size(min = 2, max = 150, message = "Project title must be between 2 and 150 characters")
    private String projectTitle;

    @NotBlank(message = "Project description is required")
    @Size(min = 5, max = 5000, message = "Project description must be at least 5 characters")
    private String description;

    @NotBlank(message = "Repository URL is required")
    @Pattern(regexp = "^https?://.+", message = "Repository URL must begin with http:// or https://")
    private String repoUrl;

    @NotBlank(message = "At least one team member name is required")
    private String memberNames;

    public TeamUpdateDto() {
    }

    public TeamUpdateDto(String name, String projectTitle, String description, String repoUrl, String memberNames) {
        this.name = name;
        this.projectTitle = projectTitle;
        this.description = description;
        this.repoUrl = repoUrl;
        this.memberNames = memberNames;
    }

    public List<String> getParsedMemberNames() {
        if (memberNames == null || memberNames.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return Arrays.stream(memberNames.split("[,\\n\\r]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getProjectTitle() {
        return projectTitle;
    }

    public void setProjectTitle(String projectTitle) {
        this.projectTitle = projectTitle;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getRepoUrl() {
        return repoUrl;
    }

    public void setRepoUrl(String repoUrl) {
        this.repoUrl = repoUrl;
    }

    public String getMemberNames() {
        return memberNames;
    }

    public void setMemberNames(String memberNames) {
        this.memberNames = memberNames;
    }
}
