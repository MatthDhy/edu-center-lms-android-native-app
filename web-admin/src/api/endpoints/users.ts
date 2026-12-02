import { http, multipartConfig } from '../http';
import type { Role, UserDto, UserImportResultDto, UserStatsDto, UserStatus } from '../types';

export const usersApi = {
  list: (params?: { role?: Role; status?: UserStatus; search?: string }) =>
    http.get<UserDto[]>('/api/admin/users', { params }),

  create: (payload: { fullName: string; email: string; phone?: string; role: Role }) =>
    http.post<UserDto>('/api/admin/users', payload),

  update: (id: number, payload: { fullName: string; email: string; phone?: string }) =>
    http.put<UserDto>(`/api/admin/users/${id}`, payload),

  updateStatus: (id: number, status: UserStatus) =>
    http.patch<UserDto>(`/api/admin/users/${id}/status`, { status }),

  resetPassword: (id: number) =>
    http.post<{ tempPassword: string }>(`/api/admin/users/${id}/reset-password`),

  remove: (id: number) => http.delete<void>(`/api/admin/users/${id}`),

  stats: () => http.get<UserStatsDto>('/api/admin/users/stats'),

  importTemplate: () => http.getBlob('/api/admin/users/import/template'),

  importExcel: (file: File) => {
    const fd = new FormData();
    fd.append('file', file);
    return http.post<UserImportResultDto>('/api/admin/users/import', fd, multipartConfig);
  },
};
