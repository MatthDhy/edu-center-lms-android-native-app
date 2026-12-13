import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowLeft,
  Bell,
  BookOpen,
  CalendarDays,
  ClipboardCheck,
  ClipboardList,
  FilePenLine,
  FileText,
  Library,
  Lock,
  LockOpen,
  Pencil,
  Plus,
  QrCode,
  Trash2,
  Upload,
  Users,
  Zap,
} from 'lucide-react';
import { useNavigate, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import { assessmentsApi } from '@/api/endpoints/assessments';
import { attendanceApi } from '@/api/endpoints/attendance';
import { coursesApi } from '@/api/endpoints/courses';
import { teacherApi } from '@/api/endpoints/teacher';
import { queryKeys } from '@/api/query-keys';
import type { AssignmentDto, MaterialDto } from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { DateText } from '@/components/shared/DateText';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import { Switch } from '@/components/ui/switch';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { fmtDateTime, fmtTime, WEEKDAYS } from '@/lib/format';
import { MaterialFormModal } from '@/portals/admin/components/MaterialFormModal';
import { CourseMaterialsTree } from '@/components/shared/CourseMaterialsTree';
import { AssignmentFormModal } from '../components/AssignmentFormModal';
import { ProjectorAttendanceDialog } from '../components/ProjectorAttendanceDialog';
import { QuizImportWizard } from '../components/QuizImportWizard';
import { QuizResultsDialog } from '../components/QuizResultsDialog';

export function TeacherCourseDetailPage() {
  const { id } = useParams();
  const courseId = Number(id);
  const navigate = useNavigate();
  const qc = useQueryClient();

  const [tab, setTab] = React.useState('lessons');
  const [projectorSessionId, setProjectorSessionId] = React.useState<number | null>(null);
  const [createSessionOpen, setCreateSessionOpen] = React.useState(false);
  const [sessionLessonId, setSessionLessonId] = React.useState('NONE');
  const [sessionDuration, setSessionDuration] = React.useState('15');
  const [creatingSession, setCreatingSession] = React.useState(false);

  const [materialModal, setMaterialModal] = React.useState<{
    open: boolean;
    defaultTopicId: number | null;
    defaultTopicLabel: string | null;
    material: MaterialDto | null;
  }>({ open: false, defaultTopicId: null, defaultTopicLabel: null, material: null });
  const [deleteMaterialTarget, setDeleteMaterialTarget] = React.useState<MaterialDto | null>(null);

  const [assignmentModal, setAssignmentModal] = React.useState<{
    open: boolean;
    assignment: AssignmentDto | null;
  }>({ open: false, assignment: null });
  const [assignmentSort, setAssignmentSort] = React.useState<string>('deadline_asc');
  const [toggleLockTarget, setToggleLockTarget] = React.useState<AssignmentDto | null>(null);
  const [deleteAssignmentTarget, setDeleteAssignmentTarget] =
    React.useState<AssignmentDto | null>(null);

  const [createQuizOpen, setCreateQuizOpen] = React.useState(false);
  const [quizTitle, setQuizTitle] = React.useState('');
  const [quizDuration, setQuizDuration] = React.useState('45');
  const [quizShuffleEnabled, setQuizShuffleEnabled] = React.useState(false);
  const [creatingQuiz, setCreatingQuiz] = React.useState(false);
  const [importOpen, setImportOpen] = React.useState(false);
  const [resultsQuizId, setResultsQuizId] = React.useState<number | null>(null);
  const [busy, setBusy] = React.useState(false);

  const courseQuery = useQuery({
    queryKey: queryKeys.teacherCourse(courseId),
    queryFn: () => teacherApi.courseDetail(courseId).then((r) => r.data),
    enabled: Number.isFinite(courseId) && courseId > 0,
  });

  const lessonsQuery = useQuery({
    queryKey: queryKeys.teacherCourseLessons(courseId),
    queryFn: () => teacherApi.courseLessons(courseId).then((r) => r.data),
    enabled: Number.isFinite(courseId),
  });

  const studentsQuery = useQuery({
    queryKey: queryKeys.teacherCourseStudents(courseId),
    queryFn: () => teacherApi.courseStudents(courseId).then((r) => r.data),
    enabled: tab === 'students' && Number.isFinite(courseId),
  });

  const sessionsQuery = useQuery({
    queryKey: queryKeys.attendanceSessions(courseId),
    queryFn: () => attendanceApi.sessions(courseId).then((r) => r.data),
    enabled: tab === 'attendance' && Number.isFinite(courseId),
  });

  const statsQuery = useQuery({
    queryKey: ['attendance', 'stats', courseId],
    queryFn: () => attendanceApi.teacherStats(courseId).then((r) => r.data),
    enabled: tab === 'attendance' && Number.isFinite(courseId),
  });

  const assignmentsQuery = useQuery({
    queryKey: queryKeys.courseAssignments(courseId, assignmentSort),
    queryFn: () => assessmentsApi.courseAssignments(courseId, assignmentSort).then((r) => r.data),
    enabled: tab === 'assignments' && Number.isFinite(courseId),
  });

  const quizzesQuery = useQuery({
    queryKey: queryKeys.courseQuizzes(courseId),
    queryFn: () => assessmentsApi.courseQuizzes(courseId).then((r) => r.data),
    enabled: tab === 'quizzes' && Number.isFinite(courseId),
  });

  const handleCreateSession = async (e: React.FormEvent) => {
    e.preventDefault();
    setCreatingSession(true);
    try {
      const res = await attendanceApi.createSession({
        courseId,
        lessonId: sessionLessonId === 'NONE' ? undefined : Number(sessionLessonId),
        durationMinutes: Number(sessionDuration || 15),
      });
      toast.success('Đã tạo phiên điểm danh');
      setCreateSessionOpen(false);
      void qc.invalidateQueries({ queryKey: queryKeys.attendanceSessions(courseId) });
      void qc.invalidateQueries({ queryKey: ['attendance', 'stats', courseId] });
      void qc.invalidateQueries({ queryKey: queryKeys.teacherHome });
      setProjectorSessionId(res.data.id);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể tạo phiên điểm danh');
    } finally {
      setCreatingSession(false);
    }
  };

  const handleDeleteMaterial = async () => {
    if (!deleteMaterialTarget) return;
    setBusy(true);
    try {
      await coursesApi.deleteMaterial(deleteMaterialTarget.id);
      toast.success('Đã xóa tài liệu');
      setDeleteMaterialTarget(null);
      void qc.invalidateQueries({ queryKey: queryKeys.courseMaterials(courseId) });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể xóa tài liệu');
    } finally {
      setBusy(false);
    }
  };

  const handleDeleteAssignment = async () => {
    if (!deleteAssignmentTarget) return;
    setBusy(true);
    try {
      await assessmentsApi.deleteAssignment(deleteAssignmentTarget.id);
      toast.success('Đã xóa bài tập');
      setDeleteAssignmentTarget(null);
      void qc.invalidateQueries({ queryKey: queryKeys.courseAssignments(courseId) });
      void qc.invalidateQueries({ queryKey: queryKeys.teacherTasks });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể xóa bài tập');
    } finally {
      setBusy(false);
    }
  };

  const handleToggleLockAssignment = async () => {
    if (!toggleLockTarget) return;
    setBusy(true);
    try {
      const nextLocked = !toggleLockTarget.locked;
      await assessmentsApi.updateAssignment(toggleLockTarget.id, { locked: nextLocked });
      toast.success(nextLocked ? 'Đã khóa nộp bài tập' : 'Đã mở lại nộp bài tập');
      setToggleLockTarget(null);
      void qc.invalidateQueries({ queryKey: ['courses', courseId, 'assignments'] });
      void qc.invalidateQueries({ queryKey: queryKeys.teacherTasks });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể đổi trạng thái khóa');
    } finally {
      setBusy(false);
    }
  };

  const handleRemindAssignment = async (assignmentId: number) => {
    try {
      const res = await assessmentsApi.remindAssignment(assignmentId);
      toast.success(`Đã gửi nhắc nhở tới ${res.data.reminded ?? 0} học viên chưa nộp`);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể gửi nhắc nhở');
    }
  };

  const handleCreateQuiz = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!quizTitle.trim()) return;
    setCreatingQuiz(true);
    try {
      const res = await assessmentsApi.createQuiz(courseId, {
        title: quizTitle.trim(),
        durationMinutes: Number(quizDuration || 45),
        shuffleEnabled: quizShuffleEnabled,
        questions: [],
      });
      toast.success('Đã tạo đề Quiz nháp');
      setCreateQuizOpen(false);
      setQuizTitle('');
      setQuizShuffleEnabled(false);
      void qc.invalidateQueries({ queryKey: queryKeys.courseQuizzes(courseId) });
      void qc.invalidateQueries({ queryKey: ['teacher', 'quizzes'] });
      navigate(`/teacher/quizzes/${res.data.id}/edit`);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể tạo Quiz');
    } finally {
      setCreatingQuiz(false);
    }
  };

  if (courseQuery.isLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-8 w-44" />
        <Skeleton className="h-56 w-full" />
      </div>
    );
  }

  if (courseQuery.isError || !courseQuery.data) {
    return (
      <div className="space-y-4">
        <Button variant="ghost" size="sm" onClick={() => navigate('/teacher/courses')}>
          <ArrowLeft className="h-4 w-4" aria-hidden="true" />
          Quay lại Lớp của tôi
        </Button>
        <ErrorState
          message={courseQuery.error?.message ?? 'Không tìm thấy lớp học'}
          onRetry={() => void courseQuery.refetch()}
        />
      </div>
    );
  }

  const course = courseQuery.data;
  const lessons = lessonsQuery.data ?? [];
  const students = studentsQuery.data ?? [];
  const sessions = sessionsQuery.data ?? [];
  const matrix = statsQuery.data;
  const assignments = assignmentsQuery.data ?? [];
  const quizzes = quizzesQuery.data ?? [];

  return (
      <div className="space-y-6">
        <div className="space-y-2">
          <Button variant="ghost" size="sm" onClick={() => navigate('/teacher/courses')}>
            <ArrowLeft className="h-4 w-4" aria-hidden="true" />
            Quay lại Lớp của tôi
          </Button>
          <PageHeader
            title={course.courseName}
            description={`${course.studentCount} học viên · ${course.heldCount}/${course.totalSessions ?? course.lessonCount} buổi học`}
            actions={<StatusBadge status={course.status} />}
          />
        </div>

        <Tabs value={tab} onValueChange={setTab}>
          <TabsList className="flex-wrap h-auto">
            <TabsTrigger value="lessons">
              <CalendarDays className="mr-1.5 h-4 w-4" aria-hidden="true" />
              Buổi học
            </TabsTrigger>
            <TabsTrigger value="students">
              <Users className="mr-1.5 h-4 w-4" aria-hidden="true" />
              Học viên
            </TabsTrigger>
            <TabsTrigger value="attendance">
              <ClipboardCheck className="mr-1.5 h-4 w-4" aria-hidden="true" />
              Điểm danh
            </TabsTrigger>
            <TabsTrigger value="materials">
              <FileText className="mr-1.5 h-4 w-4" aria-hidden="true" />
              Tài liệu
            </TabsTrigger>
            <TabsTrigger value="assignments">
              <ClipboardList className="mr-1.5 h-4 w-4" aria-hidden="true" />
              Bài tập tự luận
            </TabsTrigger>
            <TabsTrigger value="quizzes">
              <Zap className="mr-1.5 h-4 w-4" aria-hidden="true" />
              Bài Quiz
            </TabsTrigger>
          </TabsList>

          {/* Tab 1: Buổi học (chỉ đọc) */}
          <TabsContent value="lessons">
            {lessonsQuery.isLoading ? (
              <Skeleton className="h-48 w-full" />
            ) : lessons.length === 0 ? (
              <EmptyState icon={CalendarDays} title="Lớp chưa có buổi học nào" />
            ) : (
              <Card>
                <CardContent className="p-0">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>#</TableHead>
                        <TableHead>Ngày học</TableHead>
                        <TableHead>Giờ</TableHead>
                        <TableHead>Phòng</TableHead>
                        <TableHead>Chủ đề</TableHead>
                        <TableHead>Trạng thái</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {lessons.map((l, idx) => {
                        const d = new Date(l.startTime);
                        return (
                          <TableRow key={l.id}>
                            <TableCell className="tabular-nums text-muted-foreground">
                              {idx + 1}
                            </TableCell>
                            <TableCell className="font-medium">
                              {WEEKDAYS[(d.getDay() + 6) % 7]}, <DateText value={l.startTime} />
                            </TableCell>
                            <TableCell className="tabular-nums">
                              {fmtTime(l.startTime)} – {fmtTime(l.endTime)}
                            </TableCell>
                            <TableCell>{l.room || '—'}</TableCell>
                            <TableCell className="text-muted-foreground">{l.topic || '—'}</TableCell>
                            <TableCell>
                              <StatusBadge status={l.status} />
                            </TableCell>
                          </TableRow>
                        );
                      })}
                    </TableBody>
                  </Table>
                </CardContent>
              </Card>
            )}
          </TabsContent>

          {/* Tab 2: Học viên (chỉ đọc) */}
          <TabsContent value="students">
            {studentsQuery.isLoading ? (
              <Skeleton className="h-48 w-full" />
            ) : students.length === 0 ? (
              <EmptyState icon={Users} title="Lớp chưa có học viên" />
            ) : (
              <Card>
                <CardContent className="p-0">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>#</TableHead>
                        <TableHead>Học viên</TableHead>
                        <TableHead>Email</TableHead>
                        <TableHead>Số điện thoại</TableHead>
                        <TableHead>Ngày vào lớp</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {students.map((s, idx) => (
                        <TableRow key={s.studentId}>
                          <TableCell className="tabular-nums text-muted-foreground">
                            {idx + 1}
                          </TableCell>
                          <TableCell className="font-semibold">{s.fullName}</TableCell>
                          <TableCell className="text-muted-foreground">{s.email}</TableCell>
                          <TableCell className="tabular-nums">{s.phone || '—'}</TableCell>
                          <TableCell className="text-xs text-muted-foreground">
                            <DateText value={s.joinedAt} />
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </CardContent>
              </Card>
            )}
          </TabsContent>

          {/* Tab 3: Điểm danh + Projector Mode */}
          <TabsContent value="attendance" className="space-y-6">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 className="font-heading text-base font-semibold">Phiên điểm danh QR / PIN</h3>
                <p className="text-xs text-muted-foreground">
                  Tạo phiên điểm danh và bật Chế độ Chiếu lớp để học viên quét QR trên máy chiếu.
                </p>
              </div>
              <Button size="sm" onClick={() => setCreateSessionOpen(true)}>
                <QrCode className="h-4 w-4" aria-hidden="true" />
                Tạo phiên điểm danh QR/PIN
              </Button>
            </div>

            {sessionsQuery.isLoading ? (
              <Skeleton className="h-36 w-full" />
            ) : sessions.length === 0 ? (
              <EmptyState
                icon={QrCode}
                title="Chưa có phiên điểm danh nào"
                description="Bấm Tạo phiên điểm danh QR/PIN để bắt đầu điểm danh cho lớp."
              />
            ) : (
              <Card>
                <CardContent className="p-0">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>Thời gian mở</TableHead>
                        <TableHead>Mã PIN</TableHead>
                        <TableHead>Trạng thái</TableHead>
                        <TableHead>Hết hạn lúc</TableHead>
                        <TableHead className="text-right">Thao tác</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {sessions.map((s) => (
                        <TableRow key={s.id}>
                          <TableCell>
                            <DateText value={s.startTime} mode="datetime" />
                          </TableCell>
                          <TableCell className="font-mono font-bold tabular-nums text-primary">
                            {s.pinCode}
                          </TableCell>
                          <TableCell>
                            <StatusBadge
                              status={s.open ? 'ACTIVE' : 'CLOSED'}
                              label={s.open ? 'Đang mở' : 'Đã đóng'}
                            />
                          </TableCell>
                          <TableCell className="text-xs text-muted-foreground">
                            <DateText value={s.expiresAt} mode="datetime" />
                          </TableCell>
                          <TableCell className="text-right">
                            <Button
                              variant={s.open ? 'default' : 'outline'}
                              size="sm"
                              onClick={() => setProjectorSessionId(s.id)}
                            >
                              <QrCode className="h-4 w-4" aria-hidden="true" />
                              {s.open ? 'Chiếu QR/PIN' : 'Xem & sửa tay'}
                            </Button>
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </CardContent>
              </Card>
            )}

            {matrix && matrix.sessions.length > 0 && (
              <Card>
                <CardHeader>
                  <CardTitle>Thống kê chuyên cần lớp</CardTitle>
                  <CardDescription>
                    Chuyên cần trung bình: <strong>{matrix.avgAttendanceRate}%</strong> · Cảnh báo vắng &gt; 20%: <strong>{matrix.warningCount}</strong> học viên
                  </CardDescription>
                </CardHeader>
                <CardContent className="overflow-x-auto">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>Học viên</TableHead>
                        <TableHead className="text-center">Có mặt</TableHead>
                        <TableHead className="text-center">Trễ</TableHead>
                        <TableHead className="text-center">Có phép</TableHead>
                        <TableHead className="text-center">Vắng</TableHead>
                        <TableHead className="text-right">Tỷ lệ vắng</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {matrix.students.map((st) => (
                        <TableRow key={st.studentId}>
                          <TableCell className="font-medium">{st.fullName}</TableCell>
                          <TableCell className="text-center tabular-nums">{st.present}</TableCell>
                          <TableCell className="text-center tabular-nums">{st.late}</TableCell>
                          <TableCell className="text-center tabular-nums">{st.excused}</TableCell>
                          <TableCell className="text-center tabular-nums">{st.absent}</TableCell>
                          <TableCell className="text-right font-semibold tabular-nums">
                            {st.absentRate}%
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </CardContent>
              </Card>
            )}
          </TabsContent>

          {/* Tab 4: Tài liệu */}
          <TabsContent value="materials" className="space-y-4">
            <CourseMaterialsTree
              courseId={courseId}
              allowPropose
              onUploadClick={(defaultTopicId, defaultTopicLabel) =>
                setMaterialModal({
                  open: true,
                  defaultTopicId: defaultTopicId ?? null,
                  defaultTopicLabel: defaultTopicLabel ?? null,
                  material: null,
                })
              }
              onEditMaterial={(m) =>
                setMaterialModal({
                  open: true,
                  defaultTopicId: null,
                  defaultTopicLabel: null,
                  material: m,
                })
              }
              onDeleteMaterial={(m) => setDeleteMaterialTarget(m)}
              onCurriculumChanged={() => {
                void qc.invalidateQueries({ queryKey: queryKeys.teacherCourse(courseId) });
                void qc.invalidateQueries({ queryKey: ['courses', courseId, 'materials'] });
              }}
            />
          </TabsContent>

          {/* Tab 5: Bài tập tự luận */}
          <TabsContent value="assignments" className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="w-56">
                <Select value={assignmentSort} onValueChange={setAssignmentSort}>
                  <SelectTrigger aria-label="Sắp xếp bài tập">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="deadline_asc">Hạn nộp gần nhất</SelectItem>
                    <SelectItem value="created_desc">Mới tạo nhất</SelectItem>
                    <SelectItem value="pending_desc">Nhiều bài chờ chấm nhất</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <Button
                size="sm"
                onClick={() => setAssignmentModal({ open: true, assignment: null })}
              >
                <Plus className="h-4 w-4" aria-hidden="true" />
                Giao bài tập
              </Button>
            </div>

            {assignmentsQuery.isLoading ? (
              <Skeleton className="h-40 w-full" />
            ) : assignments.length === 0 ? (
              <EmptyState
                icon={ClipboardList}
                title="Lớp chưa có bài tập tự luận"
                description="Bấm Giao bài tập để giao bài tập mới cho học viên."
              />
            ) : (
              <Card>
                <CardContent className="p-0">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>Bài tập</TableHead>
                        <TableHead>Hạn nộp &amp; Quy chế</TableHead>
                        <TableHead className="text-center">Đã nộp</TableHead>
                        <TableHead className="text-center">Đã chấm</TableHead>
                        <TableHead className="text-right">Thao tác</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {assignments.map((a) => (
                        <TableRow key={a.id}>
                          <TableCell>
                            <div className="flex flex-wrap items-center gap-1.5">
                              <span className="font-semibold">{a.title}</span>
                              {a.locked && <StatusBadge status="LOCKED" label="Đã khóa" />}
                              {!a.allowLate && (
                                <StatusBadge status="CLOSED" label="Không nộp trễ" />
                              )}
                            </div>
                            <div className="text-xs text-muted-foreground">
                              {a.graded ? `Thang điểm ${a.maxScore ?? 10}` : 'Không chấm điểm'}
                            </div>
                          </TableCell>
                          <TableCell className="text-xs">
                            <DateText value={a.deadline} mode="datetime" />
                          </TableCell>
                          <TableCell className="text-center tabular-nums">
                            {a.submittedCount ?? 0}/{a.totalStudents ?? 0}
                          </TableCell>
                          <TableCell className="text-center tabular-nums">
                            {a.graded ? (a.gradedCount ?? 0) : '—'}
                          </TableCell>
                          <TableCell className="text-right">
                            <div className="inline-flex flex-wrap items-center justify-end gap-1.5">
                              <Button
                                size="sm"
                                onClick={() => navigate(`/teacher/grading?assignmentId=${a.id}`)}
                              >
                                <FilePenLine className="h-4 w-4" aria-hidden="true" />
                                Chấm bài
                              </Button>
                              <Button
                                variant="outline"
                                size="sm"
                                onClick={() => setToggleLockTarget(a)}
                              >
                                {a.locked ? (
                                  <>
                                    <LockOpen className="h-4 w-4" aria-hidden="true" />
                                    Mở lại
                                  </>
                                ) : (
                                  <>
                                    <Lock className="h-4 w-4" aria-hidden="true" />
                                    Khóa nộp
                                  </>
                                )}
                              </Button>
                              <Button
                                variant="outline"
                                size="sm"
                                title="Nhắc học viên chưa nộp"
                                onClick={() => void handleRemindAssignment(a.id)}
                              >
                                <Bell className="h-4 w-4" aria-hidden="true" />
                                Nhắc nộp
                              </Button>
                              <Button
                                variant="outline"
                                size="icon"
                                aria-label="Sửa bài tập"
                                onClick={() => setAssignmentModal({ open: true, assignment: a })}
                              >
                                <Pencil className="h-4 w-4" aria-hidden="true" />
                              </Button>
                              <Button
                                variant="destructive"
                                size="icon"
                                aria-label="Xóa bài tập"
                                onClick={() => setDeleteAssignmentTarget(a)}
                              >
                                <Trash2 className="h-4 w-4" aria-hidden="true" />
                              </Button>
                            </div>
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </CardContent>
              </Card>
            )}
          </TabsContent>

          {/* Tab 6: Bài Quiz */}
          <TabsContent value="quizzes" className="space-y-4">
            <div className="flex flex-wrap items-center justify-end gap-2">
              <Button
                variant="outline"
                size="sm"
                onClick={() => navigate(`/teacher/quizzes/bank?courseId=${courseId}`)}
              >
                <Library className="h-4 w-4" aria-hidden="true" />
                Lấy từ Kho Quiz
              </Button>

              <Button variant="outline" size="sm" onClick={() => setImportOpen(true)}>
                <Upload className="h-4 w-4" aria-hidden="true" />
                Import đề (.xlsx/.tex/.docx)
              </Button>
              <Button size="sm" onClick={() => setCreateQuizOpen(true)}>
                <Plus className="h-4 w-4" aria-hidden="true" />
                Tạo Quiz cho lớp này
              </Button>
            </div>

            {quizzesQuery.isLoading ? (
              <Skeleton className="h-40 w-full" />
            ) : quizzes.length === 0 ? (
              <EmptyState
                icon={BookOpen}
                title="Lớp chưa có bài Quiz nào"
                description="Tạo Quiz mới hoặc Import đề thi từ Excel 14 cột."
              />
            ) : (
              <Card>
                <CardContent className="p-0">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>Tên bài Quiz</TableHead>
                        <TableHead className="text-center">Số câu</TableHead>
                        <TableHead className="text-center">Thời lượng</TableHead>
                        <TableHead>Trạng thái</TableHead>
                        <TableHead className="text-right">Thao tác</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {quizzes.map((q) => (
                        <TableRow key={q.id}>
                          <TableCell>
                            <div className="flex flex-wrap items-center gap-1.5">
                              <span className="font-semibold">{q.title}</span>
                              <StatusBadge status={q.mode === 'PRACTICE' ? 'PRACTICE' : 'EXAM'} />
                              {q.shuffleEnabled && (
                                <span className="inline-flex items-center rounded-full bg-primary/10 px-2 py-0.5 text-[11px] font-semibold text-primary">
                                  Xáo đề
                                </span>
                              )}
                            </div>
                          </TableCell>
                          <TableCell className="text-center tabular-nums">
                            {q.questionCount}
                          </TableCell>
                          <TableCell className="text-center tabular-nums">
                            {q.durationMinutes != null ? `${q.durationMinutes} phút` : 'Không giới hạn'}
                          </TableCell>
                          <TableCell>
                            <StatusBadge status={q.published ? 'PUBLISHED' : 'DRAFT'} />
                          </TableCell>
                          <TableCell className="text-right">
                            <div className="inline-flex items-center gap-2">
                              <Button
                                variant="outline"
                                size="sm"
                                onClick={() => navigate(`/teacher/quizzes/${q.id}/edit`)}
                              >
                                <Pencil className="h-4 w-4" aria-hidden="true" />
                                Soạn thảo
                              </Button>
                              {q.published && (
                                <Button
                                  size="sm"
                                  onClick={() => setResultsQuizId(q.id)}
                                >
                                  Phổ điểm
                                </Button>
                              )}
                            </div>
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </CardContent>
              </Card>
            )}
          </TabsContent>
        </Tabs>

        {/* Dialog tạo phiên điểm danh */}
        <Dialog open={createSessionOpen} onOpenChange={setCreateSessionOpen}>
          <DialogContent className="max-w-md">
            <DialogHeader>
              <DialogTitle>Tạo phiên điểm danh QR / PIN</DialogTitle>
              <DialogDescription>
                Chọn buổi học gắn liền (nếu có) và thời lượng mở điểm danh.
              </DialogDescription>
            </DialogHeader>
            <form onSubmit={handleCreateSession} className="mt-4 space-y-4">
              <div className="space-y-1.5">
                <Label>Gắn với buổi học</Label>
                <Select value={sessionLessonId} onValueChange={setSessionLessonId}>
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="NONE">Điểm danh nhanh (không gắn buổi cụ thể)</SelectItem>
                    {lessons
                      .filter((l) => l.status !== 'CANCELED')
                      .map((l) => (
                        <SelectItem key={l.id} value={String(l.id)}>
                          {fmtDateTime(l.startTime)} {l.topic ? `· ${l.topic}` : ''}
                        </SelectItem>
                      ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="att-duration">Thời lượng mở (phút, 1–60)</Label>
                <Input
                  id="att-duration"
                  type="number"
                  min={1}
                  max={60}
                  value={sessionDuration}
                  onChange={(e) => setSessionDuration(e.target.value)}
                />
              </div>
              <DialogFooter>
                <Button type="button" variant="outline" onClick={() => setCreateSessionOpen(false)}>
                  Hủy
                </Button>
                <Button type="submit" disabled={creatingSession}>
                  Mở phiên &amp; Chiếu QR
                </Button>
              </DialogFooter>
            </form>
          </DialogContent>
        </Dialog>

        {/* Dialog tạo Quiz nhanh */}
        <Dialog open={createQuizOpen} onOpenChange={setCreateQuizOpen}>
          <DialogContent className="max-w-md">
            <DialogHeader>
              <DialogTitle>Tạo bài Quiz mới</DialogTitle>
              <DialogDescription>
                Khởi tạo đề nháp cho lớp {course.courseName} rồi chuyển sang trình soạn thảo KaTeX.
              </DialogDescription>
            </DialogHeader>
            <form onSubmit={handleCreateQuiz} className="mt-4 space-y-4">
              <div className="space-y-1.5">
                <Label htmlFor="new-quiz-title">Tên bài Quiz *</Label>
                <Input
                  id="new-quiz-title"
                  value={quizTitle}
                  onChange={(e) => setQuizTitle(e.target.value)}
                  placeholder="Ví dụ: Kiểm tra 15 phút Chương 1"
                  required
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="new-quiz-dur">Thời lượng (phút) *</Label>
                <Input
                  id="new-quiz-dur"
                  type="number"
                  min={1}
                  max={600}
                  value={quizDuration}
                  onChange={(e) => setQuizDuration(e.target.value)}
                  required
                />
              </div>
              <div className="flex items-center justify-between gap-3 rounded-md border border-border bg-muted/30 px-3 py-2.5">
                <div className="space-y-0.5">
                  <div className="text-sm font-medium text-foreground">
                    Xáo đề cho học viên
                  </div>
                  <div className="text-xs text-muted-foreground">
                    Đảo câu hỏi trong từng phần và đáp án A/B/C/D; đề gốc giữ nguyên.
                  </div>
                </div>
                <Switch
                  checked={quizShuffleEnabled}
                  onCheckedChange={setQuizShuffleEnabled}
                />
              </div>
              <DialogFooter>
                <Button type="button" variant="outline" onClick={() => setCreateQuizOpen(false)}>
                  Hủy
                </Button>
                <Button type="submit" disabled={creatingQuiz || !quizTitle.trim()}>
                  Vào trình soạn thảo
                </Button>
              </DialogFooter>
            </form>
          </DialogContent>
        </Dialog>

        <ProjectorAttendanceDialog
          open={Boolean(projectorSessionId)}
          onOpenChange={(open) => !open && setProjectorSessionId(null)}
          sessionId={projectorSessionId}
        />

        <MaterialFormModal
          open={materialModal.open}
          onOpenChange={(open) => setMaterialModal((prev) => ({ ...prev, open }))}
          courseId={courseId}
          curriculumRootId={course.curriculumRootId}
          defaultTopicId={materialModal.defaultTopicId}
          defaultTopicLabel={materialModal.defaultTopicLabel}
          material={materialModal.material}
          allowPropose
          onSaved={() => void qc.invalidateQueries({ queryKey: ['courses', courseId, 'materials'] })}
        />

        <AssignmentFormModal
          open={assignmentModal.open}
          onOpenChange={(open) => setAssignmentModal((p) => ({ ...p, open }))}
          courseId={courseId}
          assignment={assignmentModal.assignment}
          onSaved={() => {
            void qc.invalidateQueries({ queryKey: ['courses', courseId, 'assignments'] });
            void qc.invalidateQueries({ queryKey: queryKeys.teacherTasks });
          }}
        />

        <QuizImportWizard
          open={importOpen}
          onOpenChange={setImportOpen}
          courses={[course]}
          defaultCourseId={courseId}
          onImported={() => {
            void qc.invalidateQueries({ queryKey: queryKeys.courseQuizzes(courseId) });
            void qc.invalidateQueries({ queryKey: ['teacher', 'quizzes'] });
          }}
        />

        <QuizResultsDialog
          open={Boolean(resultsQuizId)}
          onOpenChange={(open) => !open && setResultsQuizId(null)}
          quizId={resultsQuizId}
        />

        <ConfirmDialog
          open={Boolean(deleteMaterialTarget)}
          onOpenChange={(open) => !open && setDeleteMaterialTarget(null)}
          title="Xóa tài liệu"
          description={deleteMaterialTarget ? `Xóa tài liệu "${deleteMaterialTarget.title}"?` : ''}
          confirmLabel="Xóa"
          variant="destructive"
          loading={busy}
          onConfirm={handleDeleteMaterial}
        />

        <ConfirmDialog
          open={Boolean(toggleLockTarget)}
          onOpenChange={(open) => !open && setToggleLockTarget(null)}
          title={toggleLockTarget?.locked ? 'Mở lại nộp bài tập' : 'Khóa nhận bài nộp'}
          description={
            toggleLockTarget
              ? toggleLockTarget.locked
                ? `Mở lại nhận bài nộp cho "${toggleLockTarget.title}"? Học viên trong lớp sẽ nhận được thông báo.`
                : `Khóa nhận bài nộp cho "${toggleLockTarget.title}"? Học viên chưa nộp sẽ không thể nộp thêm, và học viên đã nộp không thể xóa hay sửa bài.`
              : ''
          }
          confirmLabel={toggleLockTarget?.locked ? 'Mở lại' : 'Khóa nộp bài'}
          variant={toggleLockTarget?.locked ? 'default' : 'destructive'}
          loading={busy}
          onConfirm={handleToggleLockAssignment}
        />

        <ConfirmDialog
          open={Boolean(deleteAssignmentTarget)}
          onOpenChange={(open) => !open && setDeleteAssignmentTarget(null)}
          title="Xóa bài tập tự luận"
          description={
            deleteAssignmentTarget
              ? `Xóa bài tập "${deleteAssignmentTarget.title}"? Mọi bài nộp liên quan cũng sẽ bị xóa.`
              : ''
          }
          confirmLabel="Xóa bài tập"
          variant="destructive"
          loading={busy}
          onConfirm={handleDeleteAssignment}
        />
      </div>
  );
}
