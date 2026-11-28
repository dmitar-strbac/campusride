package com.campusride.users.dto;

import com.campusride.ratings.dto.RatingSummaryResponse;

public record UserProfileResponse(
    Long id,
    String firstName,
    String lastName,
    RatingSummaryResponse ratings,
    long completedRidesAsDriver,
    long completedRidesAsPassenger) {}
