import { http } from '../http';
import type { KnowledgeResolveDto } from '../types';

export const knowledgeApi = {
  resolve: (questionId: number, courseId: number) =>
    http.get<KnowledgeResolveDto>('/api/knowledge/resolve', {
      params: { questionId, courseId },
    }),
};
