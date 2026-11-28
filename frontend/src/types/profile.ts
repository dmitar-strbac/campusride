import type { RatingSummary } from './rating';

export type UserProfile = {
  id: number;
  firstName: string;
  lastName: string;
  ratings: RatingSummary;
  completedRidesAsDriver: number;
  completedRidesAsPassenger: number;
};

export type MyProfile = {
  profile: UserProfile;
  email: string;
};
