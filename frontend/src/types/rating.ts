import type { RideStatus } from './ride';

export type Rating = {
  id: number;
  rideId: number;
  reviewerId: number;
  reviewerName: string;
  revieweeId: number;
  score: number;
  comment: string | null;
  createdAt: string;
};

export type RatingSummary = {
  averageScore: number | null;
  ratingCount: number;
};

export type RatingOption = {
  userId: number;
  firstName: string;
  lastName: string;
  canRate: boolean;
  existingRatingId: number | null;
  existingScore: number | null;
};

export type RatingOptions = {
  rideId: number;
  rideStatus: RideStatus;
  options: RatingOption[];
};

export type CreateRatingRequest = {
  revieweeId: number;
  score: number;
  comment: string | null;
};

export type RatingPage = {
  content: Rating[];
  totalElements: number;
  totalPages: number;
  number: number;
  last: boolean;
};
