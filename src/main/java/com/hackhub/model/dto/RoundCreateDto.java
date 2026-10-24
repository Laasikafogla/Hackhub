package com.hackhub.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class RoundCreateDto {

    @NotBlank(message = "Round name is required")
    @Size(min = 2, max = 100, message = "Round name must be between 2 and 100 characters")
    private String name;

    @NotNull(message = "Advance per panel is required")
    @Positive(message = "Advance per panel must be positive")
    private Integer advancePerPanel = 2;

    public RoundCreateDto() {
    }

    public RoundCreateDto(String name, Integer advancePerPanel) {
        this.name = name;
        this.advancePerPanel = advancePerPanel;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getAdvancePerPanel() {
        return advancePerPanel;
    }

    public void setAdvancePerPanel(Integer advancePerPanel) {
        this.advancePerPanel = advancePerPanel;
    }
}
