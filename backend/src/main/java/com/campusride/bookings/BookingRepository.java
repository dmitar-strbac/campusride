package com.campusride.bookings;

import com.campusride.rides.Ride;
import com.campusride.rides.RideStatus;
import com.campusride.users.User;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {

  boolean existsByRideAndPassengerAndStatusIn(
      Ride ride, User passenger, Collection<BookingStatus> statuses);

  List<Booking> findByPassengerOrderByRideDepartureTimeDesc(User passenger);

  List<Booking> findByRideOrderByCreatedAtDesc(Ride ride);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select b from Booking b where b.id = :id")
  Optional<Booking> findByIdForUpdate(@Param("id") Long id);

  boolean existsByRideIdAndPassengerIdAndStatus(
      Long rideId, Long passengerId, BookingStatus status);

  @Query(
      """
            select distinct b.passenger.email
            from Booking b
            where b.ride.id = :rideId and b.status = :status
            """)
  Set<String> findPassengerEmailsByRideIdAndStatus(
      @Param("rideId") Long rideId, @Param("status") BookingStatus status);

  @Query(
      """
            select distinct b.passenger.id
            from Booking b
            where b.ride.id = :rideId and b.status = :status
            """)
  Set<Long> findPassengerIdsByRideIdAndStatus(
      @Param("rideId") Long rideId, @Param("status") BookingStatus status);

  @Query("select b.ride.id from Booking b where b.id = :bookingId")
  Optional<Long> findRideIdByBookingId(@Param("bookingId") Long bookingId);

  @Query(
      """
            select distinct passenger
            from Booking booking
            join booking.passenger passenger
            where booking.ride.id = :rideId
            and booking.status = :status
            order by passenger.id
            """)
  List<User> findPassengersByRideIdAndStatus(
      @Param("rideId") Long rideId, @Param("status") BookingStatus status);

  @Query(
      """
            select count(distinct b.ride.id)
            from Booking b
            where b.passenger.id = :passengerId
            and b.status = :bookingStatus
            and b.ride.status = :rideStatus
            """)
  long countParticipatedRides(
      @Param("passengerId") Long passengerId,
      @Param("bookingStatus") BookingStatus bookingStatus,
      @Param("rideStatus") RideStatus rideStatus);
}
