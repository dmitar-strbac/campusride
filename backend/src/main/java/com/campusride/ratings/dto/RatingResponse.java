package com.campusride.ratings.dto;

import com.campusride.ratings.Rating;
import java.time.LocalDateTime;

public record RatingResponse(
    Long id,
    Long rideId,
    Long reviewerId,
    String reviewerName,
    Long revieweeId,
    Integer score,
    String comment,
    LocalDateTime createdAt) {

  public static RatingResponse from(Rating rating) {
    return new RatingResponse(
        rating.getId(),
        rating.getRide().getId(),
        rating.getReviewer().getId(),
        rating.getReviewer().getFirstName() + " " + rating.getReviewer().getLastName(),
        rating.getReviewee().getId(),
        rating.getScore(),
        rating.getComment(),
        rating.getCreatedAt());
  }
}
