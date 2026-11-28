import type { CreateRatingRequest, Rating, RatingOptions, RatingPage } from '../types/rating';
import { apiClient } from './apiClient';

export const ratingsApi = {
  async getOptions(rideId: number, token: string, signal?: AbortSignal): Promise<RatingOptions> {
    const response = await apiClient.get<RatingOptions>(`/rides/${rideId}/rating-options`, {
      headers: { Authorization: `Bearer ${token}` },
      signal,
    });

    return response.data;
  },

  async create(rideId: number, data: CreateRatingRequest, token: string): Promise<Rating> {
    const response = await apiClient.post<Rating>(`/rides/${rideId}/ratings`, data, {
      headers: { Authorization: `Bearer ${token}` },
    });

    return response.data;
  },

  async getReceived(
    userId: number,
    page: number,
    token: string,
    signal?: AbortSignal,
  ): Promise<RatingPage> {
    const response = await apiClient.get<RatingPage>(`/users/${userId}/ratings`, {
      headers: { Authorization: `Bearer ${token}` },
      params: { page, size: 6 },
      signal,
    });

    return response.data;
  },
};
