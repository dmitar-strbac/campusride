package com.campusride.ratings.dto;

import com.campusride.rides.RideStatus;
import java.util.List;

public record RatingOptionsResponse(
    Long rideId, RideStatus rideStatus, List<RatingOptionResponse> options) {}
