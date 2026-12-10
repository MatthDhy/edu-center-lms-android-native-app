import { http } from '../http';
import type {
  CurriculumSummaryDto,
  PendingTopicDto,
  TopicImportResultDto,
  TopicLevel,
  TopicNodeDto,
} from '../types';

export const topicsApi = {
  curricula: () => http.get<CurriculumSummaryDto[]>('/api/topics/curricula'),

  tree: (rootId?: number | null, includePending = true) =>
    http.get<TopicNodeDto[]>('/api/topics/tree', {
      params: {
        ...(rootId != null ? { rootId } : {}),
        includePending,
      },
    }),

  proposeLesson: (payload: { parentId: number; name: string }) =>
    http.post<TopicNodeDto>('/api/topics/propose', payload),

  adminTree: (rootId?: number | null) =>
    http.get<TopicNodeDto[]>('/api/admin/topics/tree', {
      params: rootId != null ? { rootId } : undefined,
    }),

  adminCreate: (payload: {
    parentId?: number | null;
    level: TopicLevel;
    code?: string | null;
    name: string;
    orderIndex?: number | null;
  }) => http.post<TopicNodeDto>('/api/admin/topics', payload),

  adminUpdate: (
    id: number,
    payload: { code?: string | null; name?: string; orderIndex?: number }
  ) => http.put<TopicNodeDto>(`/api/admin/topics/${id}`, payload),

  adminDelete: (id: number) => http.delete<void>(`/api/admin/topics/${id}`),

  adminPending: () => http.get<PendingTopicDto[]>('/api/admin/topics/pending'),

  adminApprove: (id: number, payload?: { name?: string; orderIndex?: number }) =>
    http.post<TopicNodeDto>(`/api/admin/topics/${id}/approve`, payload ?? {}),

  adminMerge: (id: number, targetTopicId: number) =>
    http.post<void>(`/api/admin/topics/${id}/merge`, { targetTopicId }),

  adminReject: (id: number, reason?: string) =>
    http.post<void>(`/api/admin/topics/${id}/reject`, { reason: reason ?? '' }),

  adminImportFile: (file: File) => {
    const fd = new FormData();
    fd.append('file', file);
    return http.post<TopicImportResultDto>('/api/admin/topics/import', fd);
  },

  adminImportSeedMath: () => {
    const fd = new FormData();
    return http.post<TopicImportResultDto>('/api/admin/topics/import', fd, {
      params: { preset: 'math_gdpt2018' },
    });
  },
};
