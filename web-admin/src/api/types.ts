export type Role = 'ADMIN' | 'TEACHER' | 'STUDENT';
export type UserStatus = 'ACTIVE' | 'LOCKED';
export type CourseStatus = 'ACTIVE' | 'CLOSED';
export type LessonStatus = 'SCHEDULED' | 'DONE' | 'CANCELED';
export type AttendanceStatus = 'PRESENT' | 'LATE' | 'EXCUSED' | 'ABSENT';
export type LeaveStatus = 'PENDING' | 'APPROVED' | 'REJECTED';
export type BillStatus = 'UNPAID' | 'OVERDUE' | 'PAID';
export type UnmatchedStatus = 'PENDING' | 'RESOLVED' | 'IGNORED';
export type PayrollPeriodStatus = 'DRAFT' | 'APPROVED';
export type NotificationType = 'GENERAL' | 'COURSE' | 'TUITION' | 'ASSIGNMENT' | 'QUIZ' | 'ATTENDANCE' | 'LEAVE';
export type NotificationPriority = 'INFO' | 'WARNING' | 'URGENT';
export type DeadlineUrgency = 'NORMAL' | 'SOON' | 'URGENT' | 'OVERDUE' | 'CLOSED';

export interface ApiResponse<T> {
  status: number;
  message: string;
  data: T;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface UserDto {
  id: number;
  fullName: string;
  email: string;
  phone: string | null;
  avatarUrl: string | null;
  role: Role;
  status: UserStatus;
  mustChangePassword: boolean;
  createdAt: string;
}

export interface AuthResponse {
  token: string;
  role: Role;
  mustChangePassword: boolean;
  user: UserDto;
}

export interface ProfileResponse {
  user: UserDto;
  student: {
    activeCourses: number;
    attended: number;
    held: number;
    attendanceRate: number | null;
  } | null;
  teacher: {
    activeCourses: number;
    totalStudents: number;
    lessonsThisMonth: number;
  } | null;
}

export interface UserStatsDto {
  totalStudents: number;
  totalTeachers: number;
  activeUsers: number;
  lockedUsers: number;
  totalUsers: number;
}

export interface UserImportResultDto {
  created: number;
  failed: Array<{
    row: number;
    email: string;
    error: string;
  }>;
}

export interface StudentBriefDto {
  id: number;
  fullName: string;
  email: string;
  phone: string | null;
  avatarUrl: string | null;
}

export interface CourseDto {
  id: number;
  courseName: string;
  description: string | null;
  teacherId: number;
  teacherName: string;
  tuitionFee: number;
  totalSessions: number | null;
  status: CourseStatus;
  studentCount: number;
  lessonCount: number;
  heldCount: number;
  createdAt: string;
  curriculumRootId?: number | null;
  curriculumLabel?: string | null;
}

export interface LessonDto {
  id: number;
  courseId: number;
  courseName: string;
  teacherId: number;
  teacherName: string;
  room: string | null;
  topic: string | null;
  startTime: string;
  endTime: string;
  status: LessonStatus;
}

export interface EnrolledStudentDto {
  studentId: number;
  fullName: string;
  email: string;
  phone: string | null;
  avatarUrl: string | null;
  joinedAt: string;
}

export interface MaterialDto {
  id: number;
  courseId: number;
  title: string;
  description: string | null;
  fileUrl: string;
  uploadedByName: string | null;
  createdAt: string;
  topicId?: number | null;
  topicName?: string | null;
  chapterId?: number | null;
  chapterName?: string | null;
  pageHint?: string | null;
}

export type TopicLevel = 'SUBJECT' | 'GRADE' | 'CHAPTER' | 'LESSON';
export type TopicStatus = 'APPROVED' | 'PENDING';

export interface CurriculumSummaryDto {
  gradeTopicId: number;
  subjectId: number;
  subjectName: string;
  gradeName: string;
  label: string;
  chapterCount: number;
  lessonCount: number;
}

export interface TopicNodeDto {
  id: number;
  parentId: number | null;
  level: TopicLevel;
  code: string | null;
  name: string;
  orderIndex: number;
  status: TopicStatus;
  createdById: number | null;
  children: TopicNodeDto[];
}

export interface PendingTopicDto {
  id: number;
  parentId: number | null;
  parentName: string | null;
  path: string;
  name: string;
  createdById: number | null;
  createdByName: string | null;
  createdAt: string;
  materialCount: number;
  questionCount: number;
}

export interface TopicImportResultDto {
  created: number;
  updated: number;
  skipped: number;
  warnings: string[];
}

export interface MaterialLessonGroupDto {
  lessonId: number;
  lessonName: string;
  status: TopicStatus;
  orderIndex: number;
  materials: MaterialDto[];
}

export interface MaterialChapterGroupDto {
  chapterId: number;
  chapterName: string;
  orderIndex: number;
  materials: MaterialDto[];
  lessons: MaterialLessonGroupDto[];
}

export interface CourseMaterialTreeDto {
  curriculumRootId: number | null;
  curriculumLabel: string | null;
  hasCurriculum: boolean;
  chapters: MaterialChapterGroupDto[];
  uncategorized: MaterialDto[];
}

export interface KnowledgeMaterialItemDto {
  id: number;
  title: string;
  description: string | null;
  fileUrl: string;
  pageHint: string | null;
  matchedLevel: string;
  matchedTopicName: string;
}

export interface KnowledgeResolveDto {
  questionId: number;
  courseId: number;
  knowledgeNote: string | null;
  topicId: number | null;
  topicLevel: string | null;
  topicPath: string | null;
  fallbackToChapter: boolean;
  emptyReason: string | null;
  materials: KnowledgeMaterialItemDto[];
}

export interface MonthRevenueDto {
  month: string;
  amount: number;
}

export interface CourseFinanceDto {
  courseId: number;
  courseName: string;
  teacherName: string;
  studentCount: number;
  billed: number;
  paid: number;
  unpaid: number;
  overdue: number;
  paidStudents: number;
  debtStudents: number;
  revenueInMonth: number;
  collectionRate: number;
}

export interface FinanceOverviewDto {
  month: string;
  revenueMonth: number;
  revenueMonthVietQr: number;
  revenueMonthCash: number;
  outstandingTotal: number;
  outstandingCount: number;
  overdueTotal: number;
  overdueCount: number;
  monthly: MonthRevenueDto[];
  courses: CourseFinanceDto[];
}

export interface StudentFinanceDto {
  studentId: number;
  fullName: string;
  email: string;
  phone: string | null;
  billed: number;
  paid: number;
  debt: number;
  bills: number;
  overdueBills: number;
  status: 'PAID' | 'DEBT' | 'OVERDUE' | 'NO_BILL';
}

export interface CourseFinanceDetailDto {
  course: CourseFinanceDto;
  students: StudentFinanceDto[];
}

export interface BillDto {
  id: number;
  studentId: number;
  studentName: string;
  studentEmail: string;
  courseId: number;
  courseName: string;
  title: string;
  amount: number;
  paid: number;
  dueDate: string | null;
  status: BillStatus;
  transferContent: string;
  createdAt: string;
  paidAt: string | null;
  paymentId: number | null;
}

export interface ReceiptDto {
  paymentId: number;
  receiptNo: string;
  billId: number;
  studentName: string;
  courseName: string;
  title: string;
  amount: number;
  method: 'CASH' | 'VIETQR';
  paidAt: string;
  transferContent: string | null;
}

export interface UnmatchedTxnDto {
  id: number;
  bankTxnId: string | null;
  amount: number;
  content: string | null;
  reason: string;
  status: UnmatchedStatus;
  resolvedBillId: number | null;
  resolvedById: number | null;
  resolvedByName: string | null;
  resolvedAt: string | null;
  note: string | null;
  createdAt: string;
}

export interface PayrollRateDto {
  teacherId: number;
  fullName: string;
  email: string;
  hourlyRate: number | null;
}

export interface PayrollTeacherTotalDto {
  teacherId: number;
  fullName: string;
  lessons: number;
  hours: number;
  amount: number;
}

export interface PayrollItemDto {
  id: number;
  teacherId: number;
  teacherName: string;
  lessonId: number;
  description: string;
  workDate: string;
  hours: number;
  rate: number;
  amount: number;
}

export interface PayrollPeriodDto {
  periodId: number | null;
  month: string;
  status: PayrollPeriodStatus;
  total: number;
  teachers: PayrollTeacherTotalDto[];
}

export interface MyPayrollDto {
  month: string;
  status: 'NOT_READY' | 'APPROVED';
  total: number;
  hours: number;
  items: PayrollItemDto[];
}

export interface AttendanceSessionDto {
  id: number;
  courseId: number;
  courseName: string;
  lessonId: number | null;
  pinCode: string;
  qrPayload: string;
  qrExpiresInSeconds: number;
  startTime: string;
  expiresAt: string;
  open: boolean;
  studentCount: number;
}

export interface AttendanceLiveStudentDto {
  studentId: number;
  fullName: string;
  avatarUrl: string | null;
  status: AttendanceStatus;
  method: string | null;
  checkInTime: string | null;
}

export interface AttendanceLiveDto {
  session: AttendanceSessionDto;
  presentCount: number;
  total: number;
  students: AttendanceLiveStudentDto[];
}

export interface AttendanceMatrixDto {
  courseId: number;
  courseName: string;
  sessions: Array<{ id: number; startTime: string }>;
  students: Array<{
    studentId: number;
    attemptId: number | null;
    fullName: string;
    cells: AttendanceStatus[];
    present: number;
    late: number;
    excused: number;
    absent: number;
    absentRate: number;
    warning: boolean;
  }>;
  avgAttendanceRate: number;
  warningCount: number;
}

export interface LeaveDto {
  id: number;
  studentId: number;
  studentName: string;
  lessonId: number;
  courseId: number;
  courseName: string;
  lessonStart: string;
  lessonEnd: string;
  room: string | null;
  makeupLessonId: number | null;
  makeupCourseName: string | null;
  makeupStart: string | null;
  makeupEnd: string | null;
  makeupRoom: string | null;
  reason: string;
  status: LeaveStatus;
  rejectReason: string | null;
  createdAt: string;
}

export type QuizMode = 'PRACTICE' | 'EXAM';
export type RevealPolicy = 'AFTER_SUBMIT' | 'AFTER_END' | 'AT_TIME' | 'MANUAL';

export interface AssignmentDto {
  id: number;
  type: 'ESSAY' | 'QUIZ';
  courseId: number;
  courseName: string;
  title: string;
  description: string | null;
  attachmentUrl: string | null;
  deadline: string | null;
  maxScore: number | null;
  createdAt: string;
  minutesLeft: number | null;
  status: string | null;
  submittedCount: number | null;
  gradedCount: number | null;
  totalStudents: number | null;
  graded: boolean;
  quizStatus: string | null;
  quizScore: number | null;
  exitCount: number | null;
  durationMinutes: number | null;
  attemptId: number | null;
  allowLate: boolean;
  locked: boolean;
  canSubmit?: boolean | null;
  closedReason?: string | null;
  quizMode?: QuizMode | null;
  attemptCount?: number | null;
  bestScore?: number | null;
  urgencyLevel?: DeadlineUrgency | null;
}

export interface SubmissionDto {
  id: number;
  assignmentId: number;
  studentId: number;
  studentName: string;
  studentEmail: string;
  studentAvatarUrl: string | null;
  fileUrl: string;
  submittedAt: string;
  late: boolean;
  score: number | null;
  feedback: string | null;
  gradedAt: string | null;
  status: 'SUBMITTED' | 'GRADED';
}

export interface SubmissionsOverviewDto {
  assignment: AssignmentDto;
  submitted: SubmissionDto[];
  notSubmitted: StudentBriefDto[];
}

export type QuestionType = 'MCQ' | 'TRUE_FALSE' | 'SHORT_ANSWER';
export type QuestionDifficulty = 'NB' | 'TH' | 'VD' | 'VDC';

export interface QuizBlueprintDto {
  counts?: Partial<Record<QuestionDifficulty, number>> | null;
  byTopic?: Array<{ topicId: number; count: number }> | null;
}

export interface ScoringConfigDto {
  mcqPoints: number;
  trueFalsePoints: number;
  shortAnswerPoints: number;
  tfPartial: number[];
  normalizeToTen: boolean;
}

export interface QuizDto {
  id: number;
  courseId: number | null;
  courseName: string | null;
  title: string;
  description: string | null;
  durationMinutes: number | null;
  startTime: string | null;
  endTime: string | null;
  published: boolean;
  questionCount: number;
  scoringConfig?: ScoringConfigDto | null;
  gradeLevel?: string | null;
  subject?: string | null;
  template?: boolean;
  createdAt: string;
  mode?: QuizMode;
  revealPolicy?: RevealPolicy;
  revealAt?: string | null;
  answersReleased?: boolean;
  reviewAvailable?: boolean;
  reviewAvailableAt?: string | null;
  reviewLockReason?: string | null;
  showDifficultyToStudents?: boolean;
  blueprint?: QuizBlueprintDto | null;
  shuffleEnabled?: boolean;
}

export interface QuizOptionInput {
  label?: string;
  content: string;
  correct: boolean;
  imageUrl?: string | null;
  imageWidth?: number | null;
  imageHeight?: number | null;
  pendingImage?: string | null;
}

export interface QuizQuestionInput {
  type: QuestionType;
  points?: number;
  content: string;
  explanation?: string | null;
  imageUrl?: string | null;
  imageWidth?: number | null;
  imageHeight?: number | null;
  pendingImage?: string | null;
  correctAnswer?: string | null;
  options: QuizOptionInput[];
  difficulty?: QuestionDifficulty | null;
  topicId?: number | null;
  topic?: string | null;
  knowledgeNote?: string | null;
}

export interface QuizOptionDto {
  id: number;
  label?: string | null;
  content: string;
  correct: boolean;
  imageUrl?: string | null;
  imageWidth?: number | null;
  imageHeight?: number | null;
  pendingImage?: string | null;
}

export interface QuizQuestionDto {
  id: number;
  orderIndex: number;
  type: QuestionType;
  points?: number | null;
  content: string;
  explanation: string | null;
  imageUrl?: string | null;
  imageWidth?: number | null;
  imageHeight?: number | null;
  pendingImage?: string | null;
  correctAnswer?: string | null;
  options: QuizOptionDto[];
  difficulty?: QuestionDifficulty | null;
  topicId?: number | null;
  topicName?: string | null;
  topicPath?: string | null;
  knowledgeNote?: string | null;
}

export interface QuizDetailDto {
  quiz: QuizDto;
  questions: QuizQuestionDto[];
}

export interface UploadedImageDto {
  url: string;
  width: number;
  height: number;
}

export interface QuizImportResponseDto {
  quiz: QuizDto;
  warnings: string[];
  missingImages: string[];
}

export interface BatchImagesUploadResponseDto {
  matched: number;
  unmatchedUploaded: string[];
  stillMissing: string[];
}

export interface SharedTeacherDto {
  teacherId: number;
  fullName: string;
  email: string;
  grantedAt: string;
}

export interface QuizBankItemDto {
  id: number;
  title: string;
  description: string | null;
  durationMinutes: number;
  questionCount: number;
  scoringConfig: ScoringConfigDto | null;
  gradeLevel: string | null;
  subject: string | null;
  createdById: number | null;
  createdByName: string | null;
  sharedWith: SharedTeacherDto[];
  createdAt: string;
}

export interface OptionStatDto {
  optionId: number;
  label: string;
  answeredCount: number;
  correctCount: number;
  correctRate: number | null;
}

export interface DifficultyStatDto {
  difficulty: QuestionDifficulty | null;
  questionCount: number;
  correctCount: number;
  totalCount: number;
  avgCorrectRate: number | null;
}

export interface QuizResultsDto {
  quiz: QuizDto;
  totalStudents: number;
  submittedCount: number;
  inProgressCount: number;
  avgScore: number | null;
  maxScore: number | null;
  minScore: number | null;
  histogram: number[];
  students: Array<{
    studentId: number;
    attemptId: number | null;
    fullName: string;
    email: string;
    status: 'NOT_STARTED' | 'IN_PROGRESS' | 'SUBMITTED';
    score: number | null;
    exitCount: number;
    autoSubmitted: boolean;
    startedAt: string | null;
    submittedAt: string | null;
    durationSeconds: number | null;
    attemptCount?: number;
    bestScore?: number | null;
  }>;
  questionStats: Array<{
    questionId: number;
    orderIndex: number;
    type: QuestionType;
    content: string;
    answeredCount: number;
    correctCount: number;
    correctRate: number | null;
    optionStats?: OptionStatDto[];
  }>;
  difficultyStats?: DifficultyStatDto[];
}

export interface QuizReviewQuestionDto {
  id: number;
  orderIndex: number;
  type: QuestionType;
  points: number | null;
  content: string;
  explanation: string | null;
  imageUrl?: string | null;
  imageWidth?: number | null;
  imageHeight?: number | null;
  pendingImage?: string | null;
  correctAnswer?: string | null;
  options: QuizOptionDto[];
  selectedOptionId: number | null;
  tfChoices: Record<string, boolean> | null;
  answerText: string | null;
  earnedPoints: number | null;
  correct: boolean | null;
  difficulty?: QuestionDifficulty | null;
  topicId?: number | null;
  topicName?: string | null;
  topicPath?: string | null;
  knowledgeNote?: string | null;
}

export interface QuizAttemptReviewDto {
  summary: {
    attemptId: number;
    quizId: number;
    score: number;
    correctCount: number;
    totalQuestions: number;
    autoSubmitted: boolean;
    submittedAt: string | null;
  };
  courseId?: number | null;
  title: string;
  exitCount: number;
  questions: QuizReviewQuestionDto[];
  difficultyStats?: DifficultyStatDto[];
}

export interface NotificationDto {
  id: number;
  title: string;
  content: string;
  read: boolean;
  createdAt: string;
  type: NotificationType;
  courseId: number | null;
  imageUrl: string | null;
  imageWidth?: number | null;
  imageHeight?: number | null;
  refType: string | null;
  refId: number | null;
  priority?: NotificationPriority;
}

export interface BroadcastLogDto {
  id: number;
  title: string;
  content: string | null;
  imageUrl: string | null;
  imageWidth: number | null;
  imageHeight: number | null;
  target: 'ALL' | 'STUDENTS' | 'TEACHERS' | 'COURSE';
  courseId: number | null;
  courseName?: string | null;
  recipientCount: number;
  sentById: number | null;
  sentByName?: string | null;
  createdAt: string;
}

export interface LessonSummaryDto {
  lessonId: number;
  courseId: number;
  courseName: string;
  teacherName: string;
  room: string | null;
  topic: string | null;
  startTime: string;
  endTime: string;
  minutesUntilStart: number;
  ongoing: boolean;
  studentCount: number | null;
}

export interface SubmissionSummaryDto {
  submissionId: number;
  assignmentId: number;
  assignmentTitle: string;
  courseName: string;
  studentName: string;
  submittedAt: string;
  late: boolean;
}

export interface HomeTaskDto {
  id: number;
  type: 'ESSAY' | 'QUIZ';
  title: string;
  courseName: string;
  deadline: string | null;
  minutesLeft: number;
  urgent: boolean;
  urgencyLevel?: DeadlineUrgency | null;
}

export interface HomeTeacherResponse {
  user: UserDto;
  unreadNotifications: number;
  nextLesson: LessonSummaryDto | null;
  todayLessons: LessonSummaryDto[];
  pendingGradingCount: number;
  pendingLeaveCount: number;
  lessonsThisMonth: number;
  recentSubmissions: SubmissionSummaryDto[];
  upcomingTasks: HomeTaskDto[];
  recentNotifications: NotificationDto[];
}

export interface TeacherTaskDto {
  type: 'ESSAY' | 'QUIZ';
  id: number;
  courseId: number;
  courseName: string;
  title: string;
  deadline: string | null;
  graded: boolean;
  published: boolean;
  submittedCount: number;
  gradedCount: number;
  totalStudents: number;
  avgScore: number | null;
  createdAt: string;
  allowLate: boolean;
  locked: boolean;
  quizMode?: QuizMode | null;
}
