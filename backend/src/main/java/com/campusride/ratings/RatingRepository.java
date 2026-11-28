package com.campusride.ratings;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RatingRepository extends JpaRepository<Rating, Long> {

  boolean existsByRideIdAndReviewerIdAndRevieweeId(Long rideId, Long reviewerId, Long revieweeId);

  List<Rating> findByRideIdAndReviewerId(Long rideId, Long reviewerId);

  @EntityGraph(attributePaths = "reviewer")
  Page<Rating> findByRevieweeIdOrderByCreatedAtDescIdDesc(Long revieweeId, Pageable pageable);

  @Query(
      """
      select avg(r.score) as averageScore,
             count(r) as ratingCount
      from Rating r
      where r.reviewee.id = :userId
      """)
  Summary getSummary(@Param("userId") Long userId);

  interface Summary {
    Double getAverageScore();

    Long getRatingCount();
  }
}
