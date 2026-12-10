import { http, multipartConfig } from '../http';
import type {
  CourseDto,
  CourseMaterialTreeDto,
  CourseStatus,
  EnrolledStudentDto,
  LessonDto,
  MaterialDto,
} from '../types';

export const coursesApi = {
  list: (params?: { status?: CourseStatus; teacherId?: number; search?: string }) =>
    http.get<CourseDto[]>('/api/admin/courses', { params }),

  get: (id: number) => http.get<CourseDto>(`/api/admin/courses/${id}`),

  create: (payload: {
    courseName: string;
    description?: string;
    teacherId: number;
    tuitionFee: number;
    totalSessions?: number | null;
    curriculumRootId?: number | null;
  }) => http.post<CourseDto>('/api/admin/courses', payload),

  update: (
    id: number,
    payload: {
      courseName?: string;
      description?: string;
      teacherId?: number;
      tuitionFee?: number;
      totalSessions?: number | null;
      status?: CourseStatus;
      curriculumRootId?: number | null;
      clearCurriculum?: boolean;
    }
  ) => http.put<CourseDto>(`/api/admin/courses/${id}`, payload),

  updateCurriculum: (id: number, curriculumRootId: number | null) =>
    http.patch<CourseDto>(`/api/courses/${id}/curriculum`, { curriculumRootId }),

  remove: (id: number) => http.delete<void>(`/api/admin/courses/${id}`),

  lessons: (courseId: number) => http.get<LessonDto[]>(`/api/admin/courses/${courseId}/lessons`),

  addLesson: (
    courseId: number,
    payload: { room?: string; topic?: string; startTime: string; endTime: string }
  ) => http.post<LessonDto>(`/api/admin/courses/${courseId}/lessons`, payload),

  generateLessons: (
    courseId: number,
    payload: {
      startDate: string;
      daysOfWeek: number[];
      startTime: string;
      endTime: string;
      room?: string;
      topic?: string;
      sessions: number;
    }
  ) => http.post<LessonDto[]>(`/api/admin/courses/${courseId}/lessons/generate`, payload),

  updateLesson: (
    lessonId: number,
    payload: { room?: string; topic?: string; startTime?: string; endTime?: string; status?: 'SCHEDULED' | 'DONE' | 'CANCELED' }
  ) => http.put<LessonDto>(`/api/admin/lessons/${lessonId}`, payload),

  cancelLesson: (lessonId: number) => http.delete<void>(`/api/admin/lessons/${lessonId}`),

  timetable: (from: string, to: string) =>
    http.get<LessonDto[]>('/api/admin/lessons', { params: { from, to } }),

  roster: (courseId: number) =>
    http.get<EnrolledStudentDto[]>(`/api/admin/courses/${courseId}/enrollments`),

  enroll: (courseId: number, studentIds: number[]) =>
    http.post<void>(`/api/admin/courses/${courseId}/enrollments`, { studentIds }),

  removeStudent: (courseId: number, studentId: number) =>
    http.delete<void>(`/api/admin/courses/${courseId}/enrollments/${studentId}`),

  materials: (courseId: number) => http.get<MaterialDto[]>(`/api/courses/${courseId}/materials`),

  materialTree: (courseId: number, hideEmpty?: boolean) =>
    http.get<CourseMaterialTreeDto>(`/api/courses/${courseId}/materials/tree`, {
      params: hideEmpty !== undefined ? { hideEmpty } : undefined,
    }),

  addMaterial: (courseId: number, formData: FormData) =>
    http.post<MaterialDto>(`/api/courses/${courseId}/materials`, formData, multipartConfig),

  updateMaterial: (
    id: number,
    payload: {
      title?: string;
      description?: string;
      topicId?: number | null;
      clearTopic?: boolean;
      pageHint?: string | null;
    }
  ) => http.patch<MaterialDto>(`/api/materials/${id}`, payload),

  deleteMaterial: (id: number) => http.delete<void>(`/api/materials/${id}`),
};
