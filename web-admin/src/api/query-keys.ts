export const queryKeys = {
  me: ['users', 'me'] as const,
  myProfile: ['users', 'me', 'profile'] as const,

  users: (params?: { role?: string; status?: string; search?: string }) =>
    ['admin', 'users', params ?? {}] as const,
  userStats: ['admin', 'users', 'stats'] as const,

  courses: (params?: { status?: string; teacherId?: number; search?: string }) =>
    ['admin', 'courses', params ?? {}] as const,
  course: (id: number | string) => ['admin', 'courses', Number(id)] as const,
  courseLessons: (id: number | string) => ['admin', 'courses', Number(id), 'lessons'] as const,
  courseRoster: (id: number | string) => ['admin', 'courses', Number(id), 'roster'] as const,
  courseMaterials: (id: number | string) => ['courses', Number(id), 'materials'] as const,
  courseMaterialTree: (id: number | string, hideEmpty?: boolean) =>
    ['courses', Number(id), 'materials', 'tree', { hideEmpty }] as const,
  curricula: ['topics', 'curricula'] as const,
  topicTree: (rootId?: number | null, includePending = true) =>
    ['topics', 'tree', { rootId: rootId ?? null, includePending }] as const,
  adminTopicTree: (rootId?: number | null) =>
    ['admin', 'topics', 'tree', { rootId: rootId ?? null }] as const,
  adminPendingTopics: ['admin', 'topics', 'pending'] as const,
  knowledgeResolve: (questionId: number | string, courseId: number | string) =>
    ['knowledge', 'resolve', Number(questionId), Number(courseId)] as const,
  courseAssignments: (id: number | string, sort?: string) =>
    sort
      ? (['courses', Number(id), 'assignments', sort] as const)
      : (['courses', Number(id), 'assignments'] as const),
  courseQuizzes: (id: number | string) => ['courses', Number(id), 'quizzes'] as const,

  adminTimetable: (from: string, to: string) => ['admin', 'lessons', { from, to }] as const,
  adminAttendance: (courseId: number | string, from?: string, to?: string) =>
    ['admin', 'attendance', { courseId: Number(courseId), from, to }] as const,
  adminLeave: (status?: string) => ['admin', 'leave-requests', { status }] as const,

  financeOverview: (month: string) => ['admin', 'finance', 'overview', month] as const,
  financeCourse: (courseId: number | string, month: string) =>
    ['admin', 'finance', 'course', Number(courseId), month] as const,
  tuitionBills: (params?: { status?: string; courseId?: number; search?: string }) =>
    ['admin', 'tuition', 'bills', params ?? {}] as const,
  unmatchedTxns: (params?: { status?: string; page?: number; size?: number }) =>
    ['admin', 'tuition', 'unmatched', params ?? {}] as const,
  tuitionReceipt: (paymentId: number | string) => ['tuition', 'receipt', Number(paymentId)] as const,

  payrollRates: ['admin', 'payroll', 'rates'] as const,
  payrollPeriod: (month: string) => ['admin', 'payroll', 'period', month] as const,
  payrollItems: (month: string, teacherId?: number) =>
    ['admin', 'payroll', 'items', { month, teacherId }] as const,

  broadcastLogs: (page = 0, size = 20) => ['admin', 'broadcasts', { page, size }] as const,

  // Teacher Portal
  teacherHome: ['teacher', 'home'] as const,
  teacherCourses: ['teacher', 'courses', 'mine'] as const,
  teacherCourse: (id: number | string) => ['teacher', 'courses', Number(id)] as const,
  teacherCourseLessons: (id: number | string) => ['teacher', 'courses', Number(id), 'lessons'] as const,
  teacherCourseStudents: (id: number | string) => ['teacher', 'courses', Number(id), 'students'] as const,
  teacherLessons: (from: string, to: string) => ['teacher', 'lessons', { from, to }] as const,
  teacherTasks: ['teacher', 'tasks'] as const,
  teacherTasksSorted: (sort?: string) => ['teacher', 'tasks', sort ?? 'created_desc'] as const,
  teacherLeave: (status?: string) => ['teacher', 'leave-requests', { status }] as const,
  teacherPayroll: (month: string) => ['teacher', 'payroll', month] as const,

  assignmentDetail: (id: number | string) => ['assignments', Number(id)] as const,
  assignmentSubmissions: (id: number | string) => ['assignments', Number(id), 'submissions'] as const,
  submissionDetail: (id: number | string) => ['submissions', Number(id)] as const,

  quizPreview: (id: number | string) => ['quizzes', Number(id), 'preview'] as const,
  quizResults: (id: number | string) => ['quizzes', Number(id), 'results'] as const,
  quizAttemptReview: (attemptId: number | string) =>
    ['quiz-attempts', Number(attemptId), 'review'] as const,
  teacherQuizBank: (params?: { scope?: string; gradeLevel?: string; subject?: string }) =>
    ['teacher', 'quizzes', 'bank', params ?? {}] as const,
  adminQuizBank: (params?: { gradeLevel?: string; subject?: string }) =>
    ['admin', 'quizzes', 'bank', params ?? {}] as const,

  attendanceSessions: (courseId?: number | string) => ['attendance', 'sessions', { courseId }] as const,
  attendanceLive: (sessionId: number | string) => ['attendance', 'sessions', Number(sessionId), 'live'] as const,

  notifications: ['notifications'] as const,
  notificationsUnreadCount: ['notifications', 'unread-count'] as const,
};
