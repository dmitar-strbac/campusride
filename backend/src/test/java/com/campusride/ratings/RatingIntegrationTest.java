package com.campusride.ratings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.campusride.auth.JwtService;
import com.campusride.bookings.BookingRepository;
import com.campusride.bookings.BookingService;
import com.campusride.bookings.BookingStatus;
import com.campusride.bookings.dto.CreateBookingRequest;
import com.campusride.common.exceptions.RatingConflictException;
import com.campusride.ratings.dto.CreateRatingRequest;
import com.campusride.rides.RideRepository;
import com.campusride.rides.RideService;
import com.campusride.rides.RideStatus;
import com.campusride.rides.dto.CreateRideRequest;
import com.campusride.users.Role;
import com.campusride.users.User;
import com.campusride.users.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(
    properties = {
      "spring.config.import=",
      "spring.rabbitmq.dynamic=false",
      "spring.rabbitmq.listener.simple.auto-startup=false",
      "app.notifications.outbox-enabled=false",
      "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
      "spring.jpa.open-in-view=false"
    })
class RatingIntegrationTest {

  @Container @ServiceConnection
  static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine");

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwtService;
  @Autowired UserRepository users;
  @Autowired RideRepository rides;
  @Autowired BookingRepository bookings;
  @Autowired BookingService bookingService;
  @Autowired RideService rideService;
  @Autowired RatingService ratingService;
  @Autowired RatingRepository ratings;

  private User driver;
  private User passenger;
  private User outsider;
  private Long rideId;
  private Long bookingId;

  @BeforeEach
  void setUp() {
    jdbc.execute("TRUNCATE TABLE users RESTART IDENTITY CASCADE");
    jdbc.execute("TRUNCATE TABLE notification_outbox");

    driver = users.save(user("Driver", "driver@example.com"));
    passenger = users.save(user("Passenger", "passenger@example.com"));
    outsider = users.save(user("Outsider", "outsider@example.com"));

    rideId =
        rideService
            .createRide(
                new CreateRideRequest(
                    "Novi Sad",
                    "Belgrade",
                    LocalDateTime.now().plusDays(1),
                    3,
                    new BigDecimal("1000"),
                    "Test ride"),
                driver)
            .id();

    bookingId = bookingService.requestBooking(rideId, new CreateBookingRequest(1), passenger).id();

    bookingService.acceptBooking(bookingId, driver);
  }

  @Test
  void completesRideAndPublishesEvent() throws Exception {
    moveDepartureToPast();

    completeAs(driver)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.completedAt").isNotEmpty());

    assertThat(rides.findById(rideId).orElseThrow().getCompletedAt()).isNotNull();

    assertThat(
            jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM notification_outbox
                WHERE payload::jsonb ->> 'type' = 'RIDE_COMPLETED'
                """,
                Long.class))
        .isEqualTo(1L);

    completeAs(driver).andExpect(status().isConflict());

    mvc.perform(patch("/api/rides/{id}/cancel", rideId).header("Authorization", bearer(driver)))
        .andExpect(status().isConflict());
  }

  @Test
  void rejectsCompletionBeforeDepartureAndByAnotherUser() throws Exception {
    completeAs(driver).andExpect(status().isConflict());

    moveDepartureToPast();

    completeAs(passenger).andExpect(status().isForbidden());
    completeAs(outsider).andExpect(status().isForbidden());

    assertThat(rides.findById(rideId).orElseThrow().getStatus()).isEqualTo(RideStatus.ACTIVE);
  }

  @Test
  void rejectsCancellationAfterDeparture() throws Exception {
    moveDepartureToPast();

    mvc.perform(patch("/api/rides/{id}/cancel", rideId).header("Authorization", bearer(driver)))
        .andExpect(status().isConflict());
  }

  @Test
  void rejectsCompletionAndRatingForCancelledRide() throws Exception {
    rideService.cancelRide(rideId, driver);
    moveDepartureToPast();

    completeAs(driver).andExpect(status().isConflict());

    rate(passenger, driver.getId(), 5, null).andExpect(status().isConflict());
  }

  @Test
  void supportsMutualRatingsAndNormalizesComment() throws Exception {
    completeRide();

    rate(passenger, driver.getId(), 5, "  Great ride!  ")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.reviewerId").value(passenger.getId().intValue()))
        .andExpect(jsonPath("$.revieweeId").value(driver.getId().intValue()))
        .andExpect(jsonPath("$.score").value(5))
        .andExpect(jsonPath("$.comment").value("Great ride!"));

    rate(driver, passenger.getId(), 4, " ")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.comment").isEmpty());

    assertThat(ratings.count()).isEqualTo(2);

    assertThat(
            jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM notification_outbox
                WHERE payload::jsonb ->> 'type' = 'RATING_RECEIVED'
                """,
                Long.class))
        .isEqualTo(2L);
  }

  @Test
  void rejectsRatingsBeforeCompletion() throws Exception {
    rate(passenger, driver.getId(), 5, null).andExpect(status().isConflict());

    assertThat(ratings.count()).isZero();
  }

  @Test
  void rejectsSelfRatingsOutsidersAndUnrelatedRecipients() throws Exception {
    completeRide();

    rate(driver, driver.getId(), 5, null).andExpect(status().isForbidden());

    rate(outsider, driver.getId(), 5, null).andExpect(status().isForbidden());

    rate(driver, outsider.getId(), 5, null).andExpect(status().isForbidden());

    rate(passenger, outsider.getId(), 5, null).andExpect(status().isForbidden());

    assertThat(ratings.count()).isZero();
  }

  @ParameterizedTest
  @EnumSource(
      value = BookingStatus.class,
      names = {"PENDING", "REJECTED", "CANCELLED"})
  void onlyAcceptedBookingsAllowRatings(BookingStatus bookingStatus) throws Exception {

    jdbc.update("UPDATE bookings SET status = ? WHERE id = ?", bookingStatus.name(), bookingId);

    completeRide();

    rate(passenger, driver.getId(), 5, null).andExpect(status().isForbidden());

    rate(driver, passenger.getId(), 5, null).andExpect(status().isForbidden());
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 6})
  void rejectsInvalidScores(int score) throws Exception {
    completeRide();

    rate(passenger, driver.getId(), score, null).andExpect(status().isBadRequest());

    assertThat(ratings.count()).isZero();
  }

  @Test
  void rejectsMissingFieldsAndTooLongComments() throws Exception {
    completeRide();

    rate(passenger, driver.getId(), 5, "x".repeat(501)).andExpect(status().isBadRequest());

    mvc.perform(
            post("/api/rides/{id}/ratings", rideId)
                .header("Authorization", bearer(passenger))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isBadRequest());

    assertThat(ratings.count()).isZero();
  }

  @Test
  void rejectsDuplicateRatingAndDoesNotPublishAnotherEvent() throws Exception {
    completeRide();

    rate(passenger, driver.getId(), 5, null).andExpect(status().isCreated());

    rate(passenger, driver.getId(), 1, "Second attempt").andExpect(status().isConflict());

    assertThat(ratings.count()).isEqualTo(1);

    assertThat(
            jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM notification_outbox
                WHERE payload::jsonb ->> 'type' = 'RATING_RECEIVED'
                """,
                Long.class))
        .isEqualTo(1L);
  }

  @Test
  void concurrentSubmissionsCreateOnlyOneRating() throws Exception {
    completeRide();
    CountDownLatch start = new CountDownLatch(1);

    try (var executor = Executors.newFixedThreadPool(2)) {
      var first = executor.submit(rateAfter(start));
      var second = executor.submit(rateAfter(start));

      start.countDown();

      boolean firstCreated = first.get(15, TimeUnit.SECONDS);
      boolean secondCreated = second.get(15, TimeUnit.SECONDS);

      assertThat(firstCreated ^ secondCreated).isTrue();
    }

    assertThat(ratings.count()).isEqualTo(1);
  }

  @Test
  void ratingOptionsReflectCompletionAndExistingRating() throws Exception {
    mvc.perform(
            get("/api/rides/{id}/rating-options", rideId)
                .header("Authorization", bearer(passenger)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.options.length()").value(1))
        .andExpect(jsonPath("$.options[0].canRate").value(false));

    completeRide();

    mvc.perform(
            get("/api/rides/{id}/rating-options", rideId)
                .header("Authorization", bearer(passenger)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.options[0].userId").value(driver.getId().intValue()))
        .andExpect(jsonPath("$.options[0].canRate").value(true));

    rate(passenger, driver.getId(), 5, null).andExpect(status().isCreated());

    mvc.perform(
            get("/api/rides/{id}/rating-options", rideId)
                .header("Authorization", bearer(passenger)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.options[0].canRate").value(false))
        .andExpect(jsonPath("$.options[0].existingRatingId").isNumber())
        .andExpect(jsonPath("$.options[0].existingScore").value(5));

    mvc.perform(
            get("/api/rides/{id}/rating-options", rideId).header("Authorization", bearer(outsider)))
        .andExpect(status().isForbidden());
  }

  @Test
  void profilesExposeCorrectStatisticsAndProtectPrivateFields() throws Exception {
    completeRide();

    rate(passenger, driver.getId(), 5, null).andExpect(status().isCreated());

    mvc.perform(
            get("/api/users/{id}/profile", driver.getId())
                .header("Authorization", bearer(passenger)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.ratings.averageScore").value(5.0))
        .andExpect(jsonPath("$.ratings.ratingCount").value(1))
        .andExpect(jsonPath("$.completedRidesAsDriver").value(1))
        .andExpect(jsonPath("$.completedRidesAsPassenger").value(0))
        .andExpect(jsonPath("$.email").doesNotExist())
        .andExpect(jsonPath("$.password").doesNotExist());

    mvc.perform(get("/api/users/me/profile").header("Authorization", bearer(passenger)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value(passenger.getEmail()))
        .andExpect(jsonPath("$.profile.completedRidesAsPassenger").value(1))
        .andExpect(jsonPath("$.profile.ratings.ratingCount").value(0))
        .andExpect(jsonPath("$.profile.ratings.averageScore").isEmpty())
        .andExpect(jsonPath("$.password").doesNotExist());
  }

  @Test
  void calculatesAverageAcrossDifferentRides() throws Exception {
    completeRide();

    ratingService.createRating(rideId, new CreateRatingRequest(driver.getId(), 5, null), passenger);

    Long secondRideId =
        rideService
            .createRide(
                new CreateRideRequest(
                    "Belgrade",
                    "Novi Sad",
                    LocalDateTime.now().plusDays(1),
                    2,
                    new BigDecimal("1000"),
                    null),
                driver)
            .id();

    Long secondBookingId =
        bookingService.requestBooking(secondRideId, new CreateBookingRequest(1), passenger).id();

    bookingService.acceptBooking(secondBookingId, driver);

    jdbc.update(
        "UPDATE rides SET departure_time = ? WHERE id = ?",
        LocalDateTime.now().minusHours(2),
        secondRideId);

    rideService.completeRide(secondRideId, driver);

    ratingService.createRating(
        secondRideId, new CreateRatingRequest(driver.getId(), 4, null), passenger);

    mvc.perform(
            get("/api/users/{id}/profile", driver.getId())
                .header("Authorization", bearer(passenger)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.ratings.averageScore").value(4.5))
        .andExpect(jsonPath("$.ratings.ratingCount").value(2))
        .andExpect(jsonPath("$.completedRidesAsDriver").value(2));
  }

  @Test
  void paginatesRatingsAndValidatesPagination() throws Exception {
    completeRide();

    rate(passenger, driver.getId(), 5, null).andExpect(status().isCreated());

    mvc.perform(
            get("/api/users/{id}/ratings", driver.getId())
                .param("page", "0")
                .param("size", "1")
                .header("Authorization", bearer(passenger)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(1))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].score").value(5));

    mvc.perform(
            get("/api/users/{id}/ratings", driver.getId())
                .param("size", "51")
                .header("Authorization", bearer(passenger)))
        .andExpect(status().isBadRequest());

    mvc.perform(
            get("/api/users/{id}/ratings", driver.getId())
                .param("page", "-1")
                .header("Authorization", bearer(passenger)))
        .andExpect(status().isBadRequest());
  }

  @Test
  void requiresAuthenticationAndHandlesMissingResources() throws Exception {
    mvc.perform(get("/api/users/me/profile")).andExpect(status().isUnauthorized());

    mvc.perform(get("/api/users/{id}/profile", driver.getId()))
        .andExpect(status().isUnauthorized());

    mvc.perform(get("/api/users/{id}/ratings", driver.getId()))
        .andExpect(status().isUnauthorized());

    mvc.perform(patch("/api/rides/{id}/complete", rideId)).andExpect(status().isUnauthorized());

    mvc.perform(
            post("/api/rides/{id}/ratings", rideId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        new CreateRatingRequest(driver.getId(), 5, null))))
        .andExpect(status().isUnauthorized());

    mvc.perform(get("/api/users/{id}/profile", 999999).header("Authorization", bearer(passenger)))
        .andExpect(status().isNotFound());

    mvc.perform(
            post("/api/rides/{id}/ratings", 999999)
                .header("Authorization", bearer(passenger))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        new CreateRatingRequest(driver.getId(), 5, null))))
        .andExpect(status().isNotFound());
  }

  @Test
  void databaseConstraintsRejectInvalidRows() throws Exception {
    completeRide();

    Long ratingId =
        ratingService
            .createRating(rideId, new CreateRatingRequest(driver.getId(), 5, null), passenger)
            .id();

    assertThatThrownBy(() -> jdbc.update("UPDATE ratings SET score = 6 WHERE id = ?", ratingId))
        .isInstanceOf(DataIntegrityViolationException.class);

    assertThatThrownBy(
            () ->
                jdbc.update("UPDATE ratings SET reviewee_id = reviewer_id WHERE id = ?", ratingId))
        .isInstanceOf(DataIntegrityViolationException.class);

    assertThatThrownBy(
            () ->
                jdbc.update(
                    """
                    INSERT INTO ratings
                        (ride_id, reviewer_id, reviewee_id, score, comment, created_at)
                    SELECT ride_id, reviewer_id, reviewee_id, score, comment, created_at
                    FROM ratings
                    WHERE id = ?
                    """,
                    ratingId))
        .isInstanceOf(DataIntegrityViolationException.class);

    assertThat(ratings.count()).isEqualTo(1);
  }

  private Callable<Boolean> rateAfter(CountDownLatch start) {
    return () -> {
      start.await();

      try {
        ratingService.createRating(
            rideId, new CreateRatingRequest(driver.getId(), 5, null), passenger);
        return true;
      } catch (RatingConflictException ex) {
        return false;
      }
    };
  }

  private ResultActions rate(User reviewer, Long revieweeId, int score, String comment)
      throws Exception {

    return mvc.perform(
        post("/api/rides/{id}/ratings", rideId)
            .header("Authorization", bearer(reviewer))
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                objectMapper.writeValueAsString(
                    new CreateRatingRequest(revieweeId, score, comment))));
  }

  private ResultActions completeAs(User user) throws Exception {
    return mvc.perform(
        patch("/api/rides/{id}/complete", rideId).header("Authorization", bearer(user)));
  }

  private void completeRide() {
    moveDepartureToPast();
    rideService.completeRide(rideId, driver);
  }

  private void moveDepartureToPast() {
    jdbc.update(
        "UPDATE rides SET departure_time = ? WHERE id = ?",
        LocalDateTime.now().minusHours(2),
        rideId);
  }

  private String bearer(User user) {
    return "Bearer " + jwtService.generateToken(user.getEmail());
  }

  private User user(String firstName, String email) {
    return User.builder()
        .firstName(firstName)
        .lastName("Test")
        .email(email)
        .password("unused-in-these-tests")
        .role(Role.STUDENT)
        .build();
  }
}
