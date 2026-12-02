import { http } from '../http';
import type {
  AttendanceLiveDto,
  AttendanceMatrixDto,
  AttendanceSessionDto,
  AttendanceStatus,
} from '../types';

export const attendanceApi = {
  matrix: (courseId: number, from?: string, to?: string) =>
    http.get<AttendanceMatrixDto>('/api/admin/attendance', {
      params: { courseId, from: from || undefined, to: to || undefined },
    }),

  teacherStats: (courseId: number, from?: string, to?: string) =>
    http.get<AttendanceMatrixDto>('/api/attendance/stats', {
      params: { courseId, from: from || undefined, to: to || undefined },
    }),

  sessions: (courseId?: number) =>
    http.get<AttendanceSessionDto[]>('/api/attendance/sessions', {
      params: courseId ? { courseId } : undefined,
    }),

  createSession: (payload: { courseId: number; lessonId?: number; durationMinutes?: number }) =>
    http.post<AttendanceSessionDto>('/api/attendance/sessions', payload),

  live: (sessionId: number) =>
    http.get<AttendanceLiveDto>(`/api/attendance/sessions/${sessionId}/live`),

  updateRecord: (payload: { sessionId: number; studentId: number; status: AttendanceStatus }) =>
    http.patch<void>('/api/attendance/records', payload),

  closeSession: (sessionId: number) =>
    http.post<AttendanceSessionDto>(`/api/attendance/sessions/${sessionId}/close`),
};
