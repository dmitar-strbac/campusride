import type { MyProfile, UserProfile } from '../types/profile';
import { apiClient } from './apiClient';

export const profilesApi = {
  async getMine(token: string, signal?: AbortSignal): Promise<MyProfile> {
    const response = await apiClient.get<MyProfile>('/users/me/profile', {
      headers: { Authorization: `Bearer ${token}` },
      signal,
    });

    return response.data;
  },

  async getById(userId: number, token: string, signal?: AbortSignal): Promise<UserProfile> {
    const response = await apiClient.get<UserProfile>(`/users/${userId}/profile`, {
      headers: { Authorization: `Bearer ${token}` },
      signal,
    });

    return response.data;
  },
};
