package com.campusride.ratings;

import com.campusride.ratings.dto.CreateRatingRequest;
import com.campusride.ratings.dto.RatingOptionsResponse;
import com.campusride.ratings.dto.RatingResponse;
import com.campusride.users.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Ratings", description = "Mutual ratings after completed rides")
public class RatingController {

  private final RatingService ratingService;

  @Operation(summary = "Rate a driver or accepted passenger")
  @PostMapping("/rides/{rideId}/ratings")
  @ResponseStatus(HttpStatus.CREATED)
  public RatingResponse createRating(
      @PathVariable Long rideId,
      @Valid @RequestBody CreateRatingRequest request,
      @AuthenticationPrincipal User user) {

    return ratingService.createRating(rideId, request, user);
  }

  @Operation(summary = "Get my rating options for a ride")
  @GetMapping("/rides/{rideId}/rating-options")
  public RatingOptionsResponse getOptions(
      @PathVariable Long rideId, @AuthenticationPrincipal User user) {

    return ratingService.getOptions(rideId, user);
  }

  @Operation(summary = "Get ratings received by a user")
  @GetMapping("/users/{userId}/ratings")
  public Page<RatingResponse> getReceivedRatings(
      @PathVariable Long userId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "10") int size) {

    return ratingService.getReceivedRatings(userId, page, size);
  }
}
