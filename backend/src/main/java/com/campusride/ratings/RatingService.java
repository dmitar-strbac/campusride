package com.campusride.ratings;

import com.campusride.bookings.BookingRepository;
import com.campusride.bookings.BookingStatus;
import com.campusride.common.exceptions.RatingAccessDeniedException;
import com.campusride.common.exceptions.RatingConflictException;
import com.campusride.common.exceptions.RideNotFoundException;
import com.campusride.common.exceptions.UserNotFoundException;
import com.campusride.notifications.NotificationType;
import com.campusride.notifications.event.NotificationEventPublisher;
import com.campusride.ratings.dto.CreateRatingRequest;
import com.campusride.ratings.dto.RatingOptionResponse;
import com.campusride.ratings.dto.RatingOptionsResponse;
import com.campusride.ratings.dto.RatingResponse;
import com.campusride.rides.Ride;
import com.campusride.rides.RideRepository;
import com.campusride.rides.RideStatus;
import com.campusride.users.User;
import com.campusride.users.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RatingService {

  private static final String DUPLICATE_MESSAGE = "You have already rated this user for this ride";

  private final RatingRepository ratingRepository;
  private final RideRepository rideRepository;
  private final BookingRepository bookingRepository;
  private final UserRepository userRepository;
  private final NotificationEventPublisher notificationEvents;

  @Transactional
  public RatingResponse createRating(Long rideId, CreateRatingRequest request, User reviewer) {

    Ride ride = rideRepository.findByIdForUpdate(rideId).orElseThrow(RideNotFoundException::new);

    validateParticipants(ride, reviewer.getId(), request.revieweeId());

    if (ride.getStatus() != RideStatus.COMPLETED) {
      throw new RatingConflictException("Ratings are only allowed for completed rides");
    }

    if (ratingRepository.existsByRideIdAndReviewerIdAndRevieweeId(
        rideId, reviewer.getId(), request.revieweeId())) {
      throw new RatingConflictException(DUPLICATE_MESSAGE);
    }

    User reviewee =
        userRepository.findById(request.revieweeId()).orElseThrow(UserNotFoundException::new);

    Rating rating = new Rating();
    rating.setRide(ride);
    rating.setReviewer(reviewer);
    rating.setReviewee(reviewee);
    rating.setScore(request.score());
    rating.setComment(normalizeComment(request.comment()));

    Rating saved;

    try {
      saved = ratingRepository.saveAndFlush(rating);
    } catch (DataIntegrityViolationException ex) {
      if (isDuplicateRating(ex)) {
        throw new RatingConflictException(DUPLICATE_MESSAGE);
      }
      throw ex;
    }

    notificationEvents.publish(
        reviewee.getId(), NotificationType.RATING_RECEIVED, ride, null, reviewer, null);

    return RatingResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public RatingOptionsResponse getOptions(Long rideId, User user) {
    Ride ride = rideRepository.findById(rideId).orElseThrow(RideNotFoundException::new);

    List<User> targets;

    if (ride.getDriver().getId().equals(user.getId())) {
      targets = bookingRepository.findPassengersByRideIdAndStatus(rideId, BookingStatus.ACCEPTED);
    } else {
      if (!isAcceptedPassenger(rideId, user.getId())) {
        throw new RatingAccessDeniedException();
      }

      targets = List.of(ride.getDriver());
    }

    Map<Long, Rating> existingRatings =
        ratingRepository.findByRideIdAndReviewerId(rideId, user.getId()).stream()
            .collect(Collectors.toMap(rating -> rating.getReviewee().getId(), Function.identity()));

    List<RatingOptionResponse> options =
        targets.stream()
            .map(
                target -> {
                  Rating existing = existingRatings.get(target.getId());

                  return new RatingOptionResponse(
                      target.getId(),
                      target.getFirstName(),
                      target.getLastName(),
                      ride.getStatus() == RideStatus.COMPLETED && existing == null,
                      existing == null ? null : existing.getId(),
                      existing == null ? null : existing.getScore());
                })
            .toList();

    return new RatingOptionsResponse(ride.getId(), ride.getStatus(), options);
  }

  @Transactional(readOnly = true)
  public Page<RatingResponse> getReceivedRatings(Long userId, int page, int size) {
    if (page < 0 || size < 1 || size > 50) {
      throw new IllegalArgumentException("page must be >= 0 and size must be between 1 and 50");
    }

    if (!userRepository.existsById(userId)) {
      throw new UserNotFoundException();
    }

    return ratingRepository
        .findByRevieweeIdOrderByCreatedAtDescIdDesc(userId, PageRequest.of(page, size))
        .map(RatingResponse::from);
  }

  private void validateParticipants(Ride ride, Long reviewerId, Long revieweeId) {
    if (reviewerId.equals(revieweeId)) {
      throw new RatingAccessDeniedException();
    }

    Long driverId = ride.getDriver().getId();

    if (driverId.equals(reviewerId)) {
      if (!isAcceptedPassenger(ride.getId(), revieweeId)) {
        throw new RatingAccessDeniedException();
      }
      return;
    }

    if (!driverId.equals(revieweeId) || !isAcceptedPassenger(ride.getId(), reviewerId)) {
      throw new RatingAccessDeniedException();
    }
  }

  private boolean isAcceptedPassenger(Long rideId, Long userId) {
    return bookingRepository.existsByRideIdAndPassengerIdAndStatus(
        rideId, userId, BookingStatus.ACCEPTED);
  }

  private String normalizeComment(String comment) {
    if (comment == null || comment.isBlank()) {
      return null;
    }
    return comment.strip();
  }

  private boolean isDuplicateRating(Throwable error) {
    for (Throwable cause = error; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation
          && "23505".equals(violation.getSQLState())
          && "uk_ratings_ride_reviewer_reviewee".equals(violation.getConstraintName())) {
        return true;
      }
    }
    return false;
  }
}
