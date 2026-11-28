package com.campusride.ratings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.campusride.bookings.BookingRepository;
import com.campusride.bookings.BookingStatus;
import com.campusride.common.exceptions.RatingConflictException;
import com.campusride.common.exceptions.RideNotFoundException;
import com.campusride.common.exceptions.UserNotFoundException;
import com.campusride.notifications.event.NotificationEventPublisher;
import com.campusride.ratings.dto.CreateRatingRequest;
import com.campusride.rides.Ride;
import com.campusride.rides.RideRepository;
import com.campusride.rides.RideStatus;
import com.campusride.users.User;
import com.campusride.users.UserRepository;
import java.util.List;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class RatingServiceTest {

  private static final Long RIDE_ID = 7L;
  private static final Long DRIVER_ID = 1L;
  private static final Long PASSENGER_ID = 2L;
  private static final String UNIQUE_CONSTRAINT = "uk_ratings_ride_reviewer_reviewee";

  @Mock private RatingRepository ratingRepository;
  @Mock private RideRepository rideRepository;
  @Mock private BookingRepository bookingRepository;
  @Mock private UserRepository userRepository;
  @Mock private NotificationEventPublisher notificationEvents;

  @InjectMocks private RatingService ratingService;

  private User driver;
  private User passenger;
  private Ride ride;
  private CreateRatingRequest request;

  @BeforeEach
  void setUp() {
    driver = new User();
    driver.setId(DRIVER_ID);
    driver.setFirstName("Dmitar");
    driver.setLastName("Strbac");

    passenger = new User();
    passenger.setId(PASSENGER_ID);
    passenger.setFirstName("Ana");
    passenger.setLastName("Petrovic");

    ride = new Ride();
    ride.setId(RIDE_ID);
    ride.setDriver(driver);
    ride.setStatus(RideStatus.COMPLETED);

    request = new CreateRatingRequest(PASSENGER_ID, 5, "Great passenger");
  }

  @Test
  void translatesNestedDuplicateConstraintIntoRatingConflict() {
    prepareRatingSave();

    ConstraintViolationException violation = mock(ConstraintViolationException.class);
    when(violation.getSQLState()).thenReturn("23505");
    when(violation.getConstraintName()).thenReturn(UNIQUE_CONSTRAINT);

    DataIntegrityViolationException failure =
        new DataIntegrityViolationException(
            "Could not save rating", new RuntimeException("Persistence failure", violation));

    when(ratingRepository.saveAndFlush(any(Rating.class))).thenThrow(failure);

    assertThatThrownBy(() -> ratingService.createRating(RIDE_ID, request, driver))
        .isInstanceOf(RatingConflictException.class)
        .hasMessage("You have already rated this user for this ride");

    verifyNoInteractions(notificationEvents);
  }

  @ParameterizedTest
  @CsvSource({"23503, uk_ratings_ride_reviewer_reviewee", "23505, another_unique_constraint"})
  void propagatesUnrelatedConstraintViolations(String sqlState, String constraintName) {
    prepareRatingSave();

    ConstraintViolationException violation = mock(ConstraintViolationException.class);
    when(violation.getSQLState()).thenReturn(sqlState);

    // The constraint name is checked only for a unique violation.
    if ("23505".equals(sqlState)) {
      when(violation.getConstraintName()).thenReturn(constraintName);
    }

    DataIntegrityViolationException failure =
        new DataIntegrityViolationException("Could not save rating", violation);

    when(ratingRepository.saveAndFlush(any(Rating.class))).thenThrow(failure);

    assertThatThrownBy(() -> ratingService.createRating(RIDE_ID, request, driver))
        .isSameAs(failure);

    verifyNoInteractions(notificationEvents);
  }

  @Test
  void propagatesIntegrityFailureWithoutHibernateConstraintCause() {
    prepareRatingSave();

    DataIntegrityViolationException failure =
        new DataIntegrityViolationException("Unexpected integrity failure");

    when(ratingRepository.saveAndFlush(any(Rating.class))).thenThrow(failure);

    assertThatThrownBy(() -> ratingService.createRating(RIDE_ID, request, driver))
        .isSameAs(failure);

    verifyNoInteractions(notificationEvents);
  }

  @Test
  void rejectsRatingWhenRevieweeCannotBeFound() {
    prepareEligibleParticipants();
    when(userRepository.findById(PASSENGER_ID)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> ratingService.createRating(RIDE_ID, request, driver))
        .isInstanceOf(UserNotFoundException.class);

    verify(ratingRepository, never()).saveAndFlush(any(Rating.class));
    verifyNoInteractions(notificationEvents);
  }

  @Test
  void driverReceivesAcceptedPassengerAsRatingOption() {
    when(rideRepository.findById(RIDE_ID)).thenReturn(Optional.of(ride));
    when(bookingRepository.findPassengersByRideIdAndStatus(RIDE_ID, BookingStatus.ACCEPTED))
        .thenReturn(List.of(passenger));
    when(ratingRepository.findByRideIdAndReviewerId(RIDE_ID, DRIVER_ID)).thenReturn(List.of());

    var result = ratingService.getOptions(RIDE_ID, driver);

    assertThat(result.rideId()).isEqualTo(RIDE_ID);
    assertThat(result.rideStatus()).isEqualTo(RideStatus.COMPLETED);
    assertThat(result.options())
        .singleElement()
        .satisfies(
            option -> {
              assertThat(option.userId()).isEqualTo(PASSENGER_ID);
              assertThat(option.firstName()).isEqualTo("Ana");
              assertThat(option.lastName()).isEqualTo("Petrovic");
              assertThat(option.canRate()).isTrue();
              assertThat(option.existingRatingId()).isNull();
              assertThat(option.existingScore()).isNull();
            });
  }

  @Test
  void rejectsRatingOptionsForMissingRide() {
    when(rideRepository.findById(RIDE_ID)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> ratingService.getOptions(RIDE_ID, driver))
        .isInstanceOf(RideNotFoundException.class);

    verifyNoInteractions(bookingRepository, ratingRepository);
  }

  @ParameterizedTest
  @CsvSource({"-1, 10", "0, 0", "0, -1", "0, 51"})
  void rejectsInvalidPaginationBeforeAccessingRepositories(int page, int size) {
    assertThatThrownBy(() -> ratingService.getReceivedRatings(DRIVER_ID, page, size))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("page must be >= 0 and size must be between 1 and 50");

    verifyNoInteractions(userRepository, ratingRepository);
  }

  @Test
  void rejectsReceivedRatingsForMissingUser() {
    when(userRepository.existsById(DRIVER_ID)).thenReturn(false);

    assertThatThrownBy(() -> ratingService.getReceivedRatings(DRIVER_ID, 0, 10))
        .isInstanceOf(UserNotFoundException.class);

    verifyNoInteractions(ratingRepository);
  }

  private void prepareEligibleParticipants() {
    when(rideRepository.findByIdForUpdate(RIDE_ID)).thenReturn(Optional.of(ride));
    when(bookingRepository.existsByRideIdAndPassengerIdAndStatus(
            RIDE_ID, PASSENGER_ID, BookingStatus.ACCEPTED))
        .thenReturn(true);
    when(ratingRepository.existsByRideIdAndReviewerIdAndRevieweeId(
            RIDE_ID, DRIVER_ID, PASSENGER_ID))
        .thenReturn(false);
  }

  private void prepareRatingSave() {
    prepareEligibleParticipants();
    when(userRepository.findById(PASSENGER_ID)).thenReturn(Optional.of(passenger));
  }
}
