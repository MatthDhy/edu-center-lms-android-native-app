import { http, multipartConfig } from '../http';
import type { AuthResponse, ProfileResponse, UserDto } from '../types';

export const authApi = {
  login: (email: string, password: string) =>
    http.post<AuthResponse>('/api/auth/login', { email, password }),

  forceChangePassword: (newPassword: string) =>
    http.post<void>('/api/auth/force-change-password', { newPassword }),

  changePassword: (oldPassword: string, newPassword: string) =>
    http.post<void>('/api/auth/change-password', { oldPassword, newPassword }),

  logout: () => http.post<void>('/api/auth/logout'),

  forgotRequest: (email: string) =>
    http.post<void>('/api/auth/forgot-password/request', { email }),

  forgotVerify: (email: string, otp: string) =>
    http.post<{ resetToken: string }>('/api/auth/forgot-password/verify', { email, otp }),

  forgotReset: (resetToken: string, newPassword: string) =>
    http.post<void>('/api/auth/forgot-password/reset', { resetToken, newPassword }),

  getMe: () => http.get<UserDto>('/api/users/me'),

  getProfile: () => http.get<ProfileResponse>('/api/users/me/profile'),

  updateMe: (payload: { fullName?: string; phone?: string }) =>
    http.patch<UserDto>('/api/users/me', payload),

  uploadAvatar: (file: File) => {
    const fd = new FormData();
    fd.append('file', file);
    return http.post<UserDto>('/api/users/me/avatar', fd, multipartConfig);
  },

  deleteAvatar: () => http.delete<UserDto>('/api/users/me/avatar'),
};
