package com.campusride.users;

import com.campusride.bookings.BookingRepository;
import com.campusride.bookings.BookingStatus;
import com.campusride.common.exceptions.UserNotFoundException;
import com.campusride.ratings.RatingRepository;
import com.campusride.ratings.dto.RatingSummaryResponse;
import com.campusride.rides.RideRepository;
import com.campusride.rides.RideStatus;
import com.campusride.users.dto.MyProfileResponse;
import com.campusride.users.dto.UserProfileResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserProfileService {

  private final UserRepository userRepository;
  private final RideRepository rideRepository;
  private final BookingRepository bookingRepository;
  private final RatingRepository ratingRepository;

  @Transactional(readOnly = true)
  public MyProfileResponse getMyProfile(Long userId) {
    User user = findUser(userId);
    return new MyProfileResponse(buildProfile(user), user.getEmail());
  }

  @Transactional(readOnly = true)
  public UserProfileResponse getProfile(Long userId) {
    return buildProfile(findUser(userId));
  }

  private User findUser(Long userId) {
    return userRepository.findById(userId).orElseThrow(UserNotFoundException::new);
  }

  private UserProfileResponse buildProfile(User user) {
    RatingRepository.Summary summary = ratingRepository.getSummary(user.getId());

    return new UserProfileResponse(
        user.getId(),
        user.getFirstName(),
        user.getLastName(),
        new RatingSummaryResponse(summary.getAverageScore(), summary.getRatingCount()),
        rideRepository.countByDriverIdAndStatus(user.getId(), RideStatus.COMPLETED),
        bookingRepository.countParticipatedRides(
            user.getId(), BookingStatus.ACCEPTED, RideStatus.COMPLETED));
  }
}
