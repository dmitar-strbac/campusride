package com.campusride.ratings.dto;

public record RatingOptionResponse(
    Long userId,
    String firstName,
    String lastName,
    boolean canRate,
    Long existingRatingId,
    Integer existingScore) {}
