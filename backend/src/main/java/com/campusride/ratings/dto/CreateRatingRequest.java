package com.campusride.ratings.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateRatingRequest(
    @NotNull @Positive Long revieweeId,
    @NotNull @Min(1) @Max(5) Integer score,
    @Size(max = 500) String comment) {}
