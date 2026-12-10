import { http } from '../http';
import type {
  CourseDto,
  EnrolledStudentDto,
  HomeTeacherResponse,
  LessonDto,
  TeacherTaskDto,
} from '../types';

export const teacherApi = {
  home: () => http.get<HomeTeacherResponse>('/api/home/teacher'),

  myCourses: () => http.get<CourseDto[]>('/api/courses/mine'),

  courseDetail: (id: number) => http.get<CourseDto>(`/api/courses/${id}`),

  courseLessons: (id: number) => http.get<LessonDto[]>(`/api/courses/${id}/lessons`),

  courseStudents: (id: number) => http.get<EnrolledStudentDto[]>(`/api/courses/${id}/students`),

  myLessons: (from: string, to: string) =>
    http.get<LessonDto[]>('/api/lessons', { params: { from, to } }),

  tasks: (params?: { courseId?: number; sort?: string }) =>
    http.get<TeacherTaskDto[]>('/api/teacher/tasks', { params }),
};
