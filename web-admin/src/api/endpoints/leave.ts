import { http } from '../http';
import type { LeaveDto, LeaveStatus } from '../types';

export const leaveApi = {
  adminList: (status?: LeaveStatus) =>
    http.get<LeaveDto[]>('/api/admin/leave-requests', {
      params: status ? { status } : undefined,
    }),

  teacherList: (status?: LeaveStatus) =>
    http.get<LeaveDto[]>('/api/teacher/leave-requests', {
      params: status ? { status } : undefined,
    }),

  approve: (id: number) => http.patch<LeaveDto>(`/api/leave-requests/${id}/approve`),

  reject: (id: number, reason: string) =>
    http.patch<LeaveDto>(`/api/leave-requests/${id}/reject`, { reason }),
};
