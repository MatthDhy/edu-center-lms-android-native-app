import { http, multipartConfig } from '../http';
import type { BroadcastLogDto, NotificationDto, PageResponse } from '../types';

export const notificationsApi = {
  broadcast: (payload: FormData | { target: string; courseId?: number; title: string; content: string }) =>
    payload instanceof FormData
      ? http.post<unknown>('/api/admin/notifications/broadcast', payload, multipartConfig)
      : http.post<unknown>('/api/admin/notifications/broadcast', payload),

  broadcastLogs: (page = 0, size = 20) =>
    http.get<PageResponse<BroadcastLogDto>>('/api/admin/notifications/broadcasts', {
      params: { page, size },
    }),

  mine: (page = 0, size = 10) =>
    http.get<PageResponse<NotificationDto>>('/api/notifications', {
      params: { page, size },
    }),

  unreadCount: () => http.get<{ count: number }>('/api/notifications/unread-count'),

  markRead: (id: number) => http.patch<void>(`/api/notifications/${id}/read`),

  markAllRead: () => http.patch<void>('/api/notifications/read-all'),

  remove: (id: number) => http.delete<void>(`/api/notifications/${id}`),
};
