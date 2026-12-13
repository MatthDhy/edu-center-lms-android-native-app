import { http, multipartConfig } from '../http';
import type {
  AssignmentDto,
  BatchImagesUploadResponseDto,
  QuizAttemptReviewDto,
  QuizBankItemDto,
  QuizBlueprintDto,
  QuizDetailDto,
  QuizDto,
  QuizImportResponseDto,
  QuizMode,
  QuizQuestionInput,
  QuizResultsDto,
  RevealPolicy,
  ScoringConfigDto,
  SharedTeacherDto,
  SubmissionDto,
  SubmissionsOverviewDto,
  UploadedImageDto,
} from '../types';

export const assessmentsApi = {
  // Essay assignments
  courseAssignments: (courseId: number, sort?: string) =>
    http.get<AssignmentDto[]>(`/api/courses/${courseId}/assignments`, {
      params: sort ? { sort } : undefined,
    }),

  getAssignment: (id: number) => http.get<AssignmentDto>(`/api/assignments/${id}`),

  createAssignment: (courseId: number, formData: FormData) =>
    http.post<AssignmentDto>(`/api/courses/${courseId}/assignments`, formData, multipartConfig),

  updateAssignment: (
    id: number,
    payload: {
      title?: string;
      description?: string;
      deadline?: string;
      graded?: boolean;
      maxScore?: number;
      allowLate?: boolean;
      locked?: boolean;
    }
  ) => http.put<AssignmentDto>(`/api/assignments/${id}`, payload),

  deleteAssignment: (id: number) => http.delete<void>(`/api/assignments/${id}`),

  submissions: (assignmentId: number) =>
    http.get<SubmissionsOverviewDto>(`/api/assignments/${assignmentId}/submissions`),

  getSubmission: (id: number) => http.get<SubmissionDto>(`/api/submissions/${id}`),

  gradeSubmission: (id: number, payload: { score: number; feedback?: string }) =>
    http.patch<SubmissionDto>(`/api/submissions/${id}/grade`, payload),

  remindAssignment: (id: number) =>
    http.post<{ reminded: number }>(`/api/assignments/${id}/remind-all`),

  // Quizzes
  courseQuizzes: (courseId: number) =>
    http.get<QuizDto[]>(`/api/courses/${courseId}/quizzes`),

  quizTemplate: (format: 'xlsx' | 'docx' | 'tex' = 'xlsx') =>
    http.getBlob('/api/quizzes/template', { params: { format } }),

  createQuiz: (
    courseId: number,
    payload: {
      title: string;
      description?: string;
      durationMinutes?: number | null;
      startTime?: string | null;
      endTime?: string | null;
      scoringConfig?: ScoringConfigDto;
      gradeLevel?: string;
      subject?: string;
      questions?: QuizQuestionInput[];
      mode?: QuizMode;
      revealPolicy?: RevealPolicy;
      revealAt?: string | null;
      showDifficultyToStudents?: boolean;
      blueprint?: QuizBlueprintDto | null;
      shuffleEnabled?: boolean;
    }
  ) => http.post<QuizDto>(`/api/courses/${courseId}/quizzes`, payload),

  importQuiz: (courseId: number, formData: FormData) =>
    http.post<QuizImportResponseDto>(
      `/api/courses/${courseId}/quizzes/import`,
      formData,
      multipartConfig
    ),

  uploadQuizImage: (quizId: number, file: File) => {
    const fd = new FormData();
    fd.append('file', file);
    return http.post<UploadedImageDto>(`/api/quizzes/${quizId}/image`, fd, multipartConfig);
  },

  uploadQuizImages: (quizId: number, formData: FormData) =>
    http.post<BatchImagesUploadResponseDto>(
      `/api/quizzes/${quizId}/images`,
      formData,
      multipartConfig
    ),

  previewQuiz: (quizId: number) => http.get<QuizDetailDto>(`/api/quizzes/${quizId}/preview`),

  updateQuiz: (
    quizId: number,
    payload: {
      title?: string;
      description?: string;
      durationMinutes?: number | null;
      startTime?: string | null;
      endTime?: string | null;
      scoringConfig?: ScoringConfigDto;
      gradeLevel?: string;
      subject?: string;
      mode?: QuizMode;
      revealPolicy?: RevealPolicy;
      revealAt?: string | null;
      showDifficultyToStudents?: boolean;
      blueprint?: QuizBlueprintDto | null;
      shuffleEnabled?: boolean;
    }
  ) => http.put<QuizDto>(`/api/quizzes/${quizId}`, payload),

  updateQuizDeadline: (quizId: number, endTime: string | null) =>
    http.patch<QuizDto>(`/api/quizzes/${quizId}/deadline`, { endTime }),

  replaceQuizQuestions: (quizId: number, questions: QuizQuestionInput[]) =>
    http.put<QuizDetailDto>(`/api/quizzes/${quizId}/questions`, { questions }),

  publishQuiz: (quizId: number) => http.post<QuizDto>(`/api/quizzes/${quizId}/publish`),

  releaseQuizAnswers: (quizId: number) =>
    http.post<QuizDto>(`/api/quizzes/${quizId}/release-answers`),

  deleteQuiz: (quizId: number) => http.delete<void>(`/api/quizzes/${quizId}`),

  quizResults: (quizId: number) => http.get<QuizResultsDto>(`/api/quizzes/${quizId}/results`),

  reviewQuizAttempt: (attemptId: number) =>
    http.get<QuizAttemptReviewDto>(`/api/quiz-attempts/${attemptId}/review`),

  // Quiz Bank (P6)
  teacherBank: (params?: { scope?: 'mine' | 'shared'; gradeLevel?: string; subject?: string }) =>
    http.get<QuizBankItemDto[]>('/api/quizzes/bank', { params }),

  saveToBank: (quizId: number, payload?: { gradeLevel?: string; subject?: string }) =>
    http.post<QuizBankItemDto>(`/api/quizzes/${quizId}/save-to-bank`, payload ?? {}),

  cloneFromBank: (quizId: number, payload: { courseId: number; title?: string }) =>
    http.post<QuizDto>(`/api/quizzes/${quizId}/clone`, payload),

  adminBank: (params?: { gradeLevel?: string; subject?: string }) =>
    http.get<QuizBankItemDto[]>('/api/admin/quizzes/bank', { params }),

  shareQuiz: (quizId: number, teacherIds: number[]) =>
    http.post<SharedTeacherDto[]>(`/api/admin/quizzes/${quizId}/shares`, { teacherIds }),

  revokeQuizShare: (quizId: number, teacherId: number) =>
    http.delete<void>(`/api/admin/quizzes/${quizId}/shares/${teacherId}`),
};
