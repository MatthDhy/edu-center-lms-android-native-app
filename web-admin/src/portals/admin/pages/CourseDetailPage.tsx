import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowLeft,
  CalendarDays,
  ClipboardList,
  ExternalLink,
  FileText,
  Info,
  Pencil,
  Plus,
  Repeat,
  Trash2,
  UserCheck,
  UserMinus,
  UserPlus,
  Users,
} from 'lucide-react';
import { useNavigate, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import { assessmentsApi } from '@/api/endpoints/assessments';
import { coursesApi } from '@/api/endpoints/courses';
import { usersApi } from '@/api/endpoints/users';
import { queryKeys } from '@/api/query-keys';
import type { EnrolledStudentDto, LessonDto, MaterialDto } from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { DateText } from '@/components/shared/DateText';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { MoneyText } from '@/components/shared/MoneyText';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Skeleton } from '@/components/ui/skeleton';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { fmtTime, WEEKDAYS } from '@/lib/format';
import { ChangeTeacherDialog } from '../components/ChangeTeacherDialog';
import { CourseFormModal } from '../components/CourseFormModal';
import { EnrollStudentsModal } from '../components/EnrollStudentsModal';
import { GenerateLessonsModal } from '../components/GenerateLessonsModal';
import { LessonFormModal } from '../components/LessonFormModal';
import { MaterialFormModal } from '../components/MaterialFormModal';
import { QuizResultsModal } from '../components/QuizResultsModal';
import { SubmissionsModal } from '../components/SubmissionsModal';

export function CourseDetailPage() {
  const { id } = useParams();
  const courseId = Number(id);
  const navigate = useNavigate();
  const qc = useQueryClient();

  const [tab, setTab] = React.useState('info');
  const [courseFormOpen, setCourseFormOpen] = React.useState(false);
  const [changeTeacherOpen, setChangeTeacherOpen] = React.useState(false);
  const [deleteCourseOpen, setDeleteCourseOpen] = React.useState(false);
  const [lessonModal, setLessonModal] = React.useState<{
    open: boolean;
    lesson: LessonDto | null;
  }>({ open: false, lesson: null });
  const [genOpen, setGenOpen] = React.useState(false);
  const [enrollOpen, setEnrollOpen] = React.useState(false);
  const [materialOpen, setMaterialOpen] = React.useState(false);

  const [cancelLessonTarget, setCancelLessonTarget] = React.useState<LessonDto | null>(null);
  const [removeStudentTarget, setRemoveStudentTarget] = React.useState<EnrolledStudentDto | null>(
    null
  );
  const [deleteMaterialTarget, setDeleteMaterialTarget] = React.useState<MaterialDto | null>(null);
  const [submissionsAssignmentId, setSubmissionsAssignmentId] = React.useState<number | null>(null);
  const [quizResultsId, setQuizResultsId] = React.useState<number | null>(null);
  const [busy, setBusy] = React.useState(false);

  const courseQuery = useQuery({
    queryKey: queryKeys.course(courseId),
    queryFn: () => coursesApi.get(courseId).then((r) => r.data),
    enabled: Number.isFinite(courseId) && courseId > 0,
  });

  const teachersQuery = useQuery({
    queryKey: queryKeys.users({ role: 'TEACHER', status: 'ACTIVE' }),
    queryFn: () => usersApi.list({ role: 'TEACHER', status: 'ACTIVE' }).then((r) => r.data),
  });

  const lessonsQuery = useQuery({
    queryKey: queryKeys.courseLessons(courseId),
    queryFn: () => coursesApi.lessons(courseId).then((r) => r.data),
    enabled: tab === 'lessons' && Number.isFinite(courseId),
  });

  const rosterQuery = useQuery({
    queryKey: queryKeys.courseRoster(courseId),
    queryFn: () => coursesApi.roster(courseId).then((r) => r.data),
    enabled: tab === 'students' && Number.isFinite(courseId),
  });

  const assignmentsQuery = useQuery({
    queryKey: queryKeys.courseAssignments(courseId),
    queryFn: () => assessmentsApi.courseAssignments(courseId).then((r) => r.data),
    enabled: tab === 'assessments' && Number.isFinite(courseId),
  });

  const quizzesQuery = useQuery({
    queryKey: queryKeys.courseQuizzes(courseId),
    queryFn: () => assessmentsApi.courseQuizzes(courseId).then((r) => r.data),
    enabled: tab === 'assessments' && Number.isFinite(courseId),
  });

  const materialsQuery = useQuery({
    queryKey: queryKeys.courseMaterials(courseId),
    queryFn: () => coursesApi.materials(courseId).then((r) => r.data),
    enabled: tab === 'materials' && Number.isFinite(courseId),
  });

  const invalidateCourse = () => {
    void qc.invalidateQueries({ queryKey: queryKeys.course(courseId) });
    void qc.invalidateQueries({ queryKey: ['admin', 'courses'] });
    void qc.invalidateQueries({ queryKey: queryKeys.courseLessons(courseId) });
    void qc.invalidateQueries({ queryKey: queryKeys.courseRoster(courseId) });
    void qc.invalidateQueries({ queryKey: queryKeys.courseMaterials(courseId) });
  };

  const handleDeleteCourse = async () => {
    setBusy(true);
    try {
      await coursesApi.remove(courseId);
      toast.success('Đã xóa lớp học');
      void qc.invalidateQueries({ queryKey: ['admin', 'courses'] });
      navigate('/admin/courses', { replace: true });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể xóa lớp học');
    } finally {
      setBusy(false);
    }
  };

  const handleCancelLesson = async () => {
    if (!cancelLessonTarget) return;
    setBusy(true);
    try {
      await coursesApi.cancelLesson(cancelLessonTarget.id);
      toast.success('Đã hủy buổi học');
      setCancelLessonTarget(null);
      invalidateCourse();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể hủy buổi học');
    } finally {
      setBusy(false);
    }
  };

  const handleRemoveStudent = async () => {
    if (!removeStudentTarget) return;
    setBusy(true);
    try {
      await coursesApi.removeStudent(courseId, removeStudentTarget.studentId);
      toast.success(`Đã rút ${removeStudentTarget.fullName} khỏi lớp`);
      setRemoveStudentTarget(null);
      invalidateCourse();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể rút học viên');
    } finally {
      setBusy(false);
    }
  };

  const handleDeleteMaterial = async () => {
    if (!deleteMaterialTarget) return;
    setBusy(true);
    try {
      await coursesApi.deleteMaterial(deleteMaterialTarget.id);
      toast.success('Đã xóa tài liệu');
      setDeleteMaterialTarget(null);
      invalidateCourse();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể xóa tài liệu');
    } finally {
      setBusy(false);
    }
  };

  if (courseQuery.isLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-8 w-40" />
        <Skeleton className="h-48 w-full" />
      </div>
    );
  }

  if (courseQuery.isError || !courseQuery.data) {
    return (
      <div className="space-y-4">
        <Button variant="ghost" size="sm" onClick={() => navigate('/admin/courses')}>
          <ArrowLeft className="h-4 w-4" aria-hidden="true" />
          Quay lại danh sách
        </Button>
        <ErrorState
          message={courseQuery.error?.message ?? 'Không tìm thấy lớp học'}
          onRetry={() => void courseQuery.refetch()}
        />
      </div>
    );
  }

  const course = courseQuery.data;
  const teachers = teachersQuery.data ?? [];
  const lessons = lessonsQuery.data ?? [];
  const roster = rosterQuery.data ?? [];
  const assignments = assignmentsQuery.data ?? [];
  const quizzes = quizzesQuery.data ?? [];
  const materials = materialsQuery.data ?? [];

  return (
    <div className="space-y-6">
      <div className="space-y-3">
        <Button variant="ghost" size="sm" onClick={() => navigate('/admin/courses')}>
          <ArrowLeft className="h-4 w-4" aria-hidden="true" />
          Quay lại danh sách lớp
        </Button>

        <PageHeader
          title={course.courseName}
          description={`Giảng viên: ${course.teacherName} · ${course.studentCount} học viên · ${course.lessonCount} buổi đã xếp`}
          actions={
            <>
              <StatusBadge status={course.status} />
              <Button variant="outline" size="sm" onClick={() => setCourseFormOpen(true)}>
                <Pencil className="h-4 w-4" aria-hidden="true" />
                Sửa lớp
              </Button>
              <Button variant="destructive" size="sm" onClick={() => setDeleteCourseOpen(true)}>
                <Trash2 className="h-4 w-4" aria-hidden="true" />
                Xóa lớp
              </Button>
            </>
          }
        />
      </div>

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList className="flex-wrap h-auto">
          <TabsTrigger value="info">
            <Info className="mr-1.5 h-4 w-4" aria-hidden="true" />
            Tổng quan
          </TabsTrigger>
          <TabsTrigger value="lessons">
            <CalendarDays className="mr-1.5 h-4 w-4" aria-hidden="true" />
            Buổi học
          </TabsTrigger>
          <TabsTrigger value="students">
            <Users className="mr-1.5 h-4 w-4" aria-hidden="true" />
            Học viên
          </TabsTrigger>
          <TabsTrigger value="assessments">
            <ClipboardList className="mr-1.5 h-4 w-4" aria-hidden="true" />
            Bài tập &amp; Quiz
          </TabsTrigger>
          <TabsTrigger value="materials">
            <FileText className="mr-1.5 h-4 w-4" aria-hidden="true" />
            Tài liệu
          </TabsTrigger>
        </TabsList>

        {/* Tab 1: Tổng quan */}
        <TabsContent value="info">
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
            <Card className="lg:col-span-2">
              <CardHeader>
                <CardTitle>Thông tin lớp học</CardTitle>
              </CardHeader>
              <CardContent className="grid grid-cols-1 gap-4 sm:grid-cols-2 text-sm">
                <div>
                  <div className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                    Tên lớp
                  </div>
                  <div className="mt-1 font-semibold">{course.courseName}</div>
                </div>
                <div>
                  <div className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                    Học phí
                  </div>
                  <div className="mt-1 font-semibold">
                    <MoneyText amount={course.tuitionFee} />
                  </div>
                </div>
                <div>
                  <div className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                    Tổng số buổi dự kiến
                  </div>
                  <div className="mt-1 font-semibold tabular-nums">
                    {course.totalSessions ?? '—'}
                  </div>
                </div>
                <div>
                  <div className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                    Tiến độ buổi học
                  </div>
                  <div className="mt-1 font-semibold tabular-nums">
                    {course.heldCount} đã diễn ra / {course.lessonCount} đã xếp
                  </div>
                </div>
                <div>
                  <div className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                    Sĩ số hiện tại
                  </div>
                  <div className="mt-1 font-semibold tabular-nums">
                    {course.studentCount} học viên
                  </div>
                </div>
                <div>
                  <div className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                    Ngày tạo
                  </div>
                  <div className="mt-1">
                    <DateText value={course.createdAt} />
                  </div>
                </div>
                <div className="sm:col-span-2">
                  <div className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                    Mô tả khóa học
                  </div>
                  <p className="mt-1 whitespace-pre-line text-muted-foreground">
                    {course.description || 'Chưa có mô tả.'}
                  </p>
                </div>
              </CardContent>
            </Card>

            <Card>
              <CardHeader>
                <CardTitle className="flex items-center gap-2">
                  <UserCheck className="h-4 w-4" aria-hidden="true" />
                  Giảng viên phụ trách
                </CardTitle>
                <CardDescription>
                  Hệ thống tự kiểm tra trùng lịch dạy khi thay đổi giảng viên.
                </CardDescription>
              </CardHeader>
              <CardContent className="space-y-4">
                <div className="rounded-md border border-border bg-muted/40 p-3.5">
                  <div className="text-xs text-muted-foreground">Hiện tại</div>
                  <div className="mt-0.5 text-base font-semibold">{course.teacherName}</div>
                </div>
                <Button
                  className="w-full"
                  variant="outline"
                  onClick={() => setChangeTeacherOpen(true)}
                >
                  Đổi giảng viên
                </Button>
              </CardContent>
            </Card>
          </div>
        </TabsContent>

        {/* Tab 2: Buổi học */}
        <TabsContent value="lessons" className="space-y-4">
          <div className="flex flex-wrap items-center justify-end gap-2">
            <Button variant="outline" size="sm" onClick={() => setGenOpen(true)}>
              <Repeat className="h-4 w-4" aria-hidden="true" />
              Sinh lịch lặp
            </Button>
            <Button size="sm" onClick={() => setLessonModal({ open: true, lesson: null })}>
              <Plus className="h-4 w-4" aria-hidden="true" />
              Thêm buổi
            </Button>
          </div>

          {lessonsQuery.isLoading ? (
            <Skeleton className="h-48 w-full" />
          ) : lessons.length === 0 ? (
            <EmptyState
              icon={CalendarDays}
              title="Lớp chưa có buổi học nào"
              description="Dùng Sinh lịch lặp để tạo nhanh lịch học hàng tuần hoặc thêm từng buổi lẻ."
            />
          ) : (
            <div className="rounded-lg border border-border bg-card overflow-hidden">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>#</TableHead>
                    <TableHead>Ngày học</TableHead>
                    <TableHead>Khung giờ</TableHead>
                    <TableHead>Phòng</TableHead>
                    <TableHead>Chủ đề</TableHead>
                    <TableHead>Trạng thái</TableHead>
                    <TableHead className="text-right">Thao tác</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {lessons.map((l, idx) => {
                    const d = new Date(l.startTime);
                    return (
                      <TableRow
                        key={l.id}
                        className={l.status === 'CANCELED' ? 'opacity-60' : undefined}
                      >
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
                        <TableCell className="text-right">
                          <div className="inline-flex items-center gap-1.5">
                            <Button
                              variant="outline"
                              size="sm"
                              onClick={() => setLessonModal({ open: true, lesson: l })}
                            >
                              Sửa buổi
                            </Button>
                            {l.status !== 'CANCELED' && (
                              <Button
                                variant="destructive"
                                size="sm"
                                onClick={() => setCancelLessonTarget(l)}
                              >
                                Hủy buổi
                              </Button>
                            )}
                          </div>
                        </TableCell>
                      </TableRow>
                    );
                  })}
                </TableBody>
              </Table>
            </div>
          )}
        </TabsContent>

        {/* Tab 3: Học viên */}
        <TabsContent value="students" className="space-y-4">
          <div className="flex justify-end">
            <Button size="sm" onClick={() => setEnrollOpen(true)}>
              <UserPlus className="h-4 w-4" aria-hidden="true" />
              Xếp học viên vào lớp
            </Button>
          </div>

          {rosterQuery.isLoading ? (
            <Skeleton className="h-48 w-full" />
          ) : roster.length === 0 ? (
            <EmptyState
              icon={Users}
              title="Lớp chưa có học viên"
              description="Bấm Xếp học viên vào lớp để thêm học viên đang hoạt động."
            />
          ) : (
            <div className="rounded-lg border border-border bg-card overflow-hidden">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Học viên</TableHead>
                    <TableHead>Liên hệ</TableHead>
                    <TableHead>Ngày vào lớp</TableHead>
                    <TableHead className="text-right">Thao tác</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {roster.map((s) => (
                    <TableRow key={s.studentId}>
                      <TableCell className="font-medium">{s.fullName}</TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        {s.email}
                        {s.phone ? ` · ${s.phone}` : ''}
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        <DateText value={s.joinedAt} />
                      </TableCell>
                      <TableCell className="text-right">
                        <Button
                          variant="outline"
                          size="sm"
                          className="text-destructive"
                          onClick={() => setRemoveStudentTarget(s)}
                        >
                          <UserMinus className="h-4 w-4" aria-hidden="true" />
                          Rút khỏi lớp
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          )}
        </TabsContent>

        {/* Tab 4: Bài tập & Quiz (chỉ đọc) */}
        <TabsContent value="assessments" className="space-y-6">
          <Card>
            <CardHeader>
              <CardTitle>Bài tập tự luận (Chỉ đọc)</CardTitle>
              <CardDescription>
                Giảng viên giao và chấm bài trên Cổng Giảng viên hoặc Android.
              </CardDescription>
            </CardHeader>
            <CardContent>
              {assignmentsQuery.isLoading ? (
                <Skeleton className="h-32 w-full" />
              ) : assignments.length === 0 ? (
                <EmptyState title="Lớp chưa có bài tập tự luận" className="py-8" />
              ) : (
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>Tiêu đề</TableHead>
                      <TableHead>Hạn nộp</TableHead>
                      <TableHead className="text-center">Đã nộp</TableHead>
                      <TableHead className="text-center">Đã chấm</TableHead>
                      <TableHead className="text-right">Thao tác</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {assignments.map((a) => (
                      <TableRow key={a.id}>
                        <TableCell className="font-medium">{a.title}</TableCell>
                        <TableCell className="text-xs">
                          <DateText value={a.deadline} mode="datetime" />
                        </TableCell>
                        <TableCell className="text-center tabular-nums">
                          {a.submittedCount ?? 0}/{a.totalStudents ?? 0}
                        </TableCell>
                        <TableCell className="text-center tabular-nums">
                          {a.graded ? (a.gradedCount ?? 0) : 'Không chấm'}
                        </TableCell>
                        <TableCell className="text-right">
                          <Button
                            variant="outline"
                            size="sm"
                            onClick={() => setSubmissionsAssignmentId(a.id)}
                          >
                            Xem bài nộp
                          </Button>
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              )}
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <CardTitle>Bài Quiz (Chỉ đọc)</CardTitle>
            </CardHeader>
            <CardContent>
              {quizzesQuery.isLoading ? (
                <Skeleton className="h-32 w-full" />
              ) : quizzes.length === 0 ? (
                <EmptyState title="Lớp chưa có bài Quiz nào" className="py-8" />
              ) : (
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>Tên đề</TableHead>
                      <TableHead className="text-center">Số câu</TableHead>
                      <TableHead className="text-center">Thời lượng</TableHead>
                      <TableHead>Trạng thái</TableHead>
                      <TableHead className="text-right">Thao tác</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {quizzes.map((q) => (
                      <TableRow key={q.id}>
                        <TableCell className="font-medium">{q.title}</TableCell>
                        <TableCell className="text-center tabular-nums">
                          {q.questionCount}
                        </TableCell>
                        <TableCell className="text-center tabular-nums">
                          {q.durationMinutes} phút
                        </TableCell>
                        <TableCell>
                          <StatusBadge status={q.published ? 'PUBLISHED' : 'DRAFT'} />
                        </TableCell>
                        <TableCell className="text-right">
                          <Button
                            variant="outline"
                            size="sm"
                            disabled={!q.published}
                            onClick={() => setQuizResultsId(q.id)}
                          >
                            Xem phổ điểm
                          </Button>
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              )}
            </CardContent>
          </Card>
        </TabsContent>

        {/* Tab 5: Tài liệu */}
        <TabsContent value="materials" className="space-y-4">
          <div className="flex justify-end">
            <Button size="sm" onClick={() => setMaterialOpen(true)}>
              <Plus className="h-4 w-4" aria-hidden="true" />
              Đăng tài liệu
            </Button>
          </div>

          {materialsQuery.isLoading ? (
            <Skeleton className="h-40 w-full" />
          ) : materials.length === 0 ? (
            <EmptyState
              icon={FileText}
              title="Lớp chưa có tài liệu"
              description="Đăng slide bài giảng, đề cương hoặc tài liệu tham khảo cho lớp."
            />
          ) : (
            <div className="rounded-lg border border-border bg-card overflow-hidden">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Tài liệu</TableHead>
                    <TableHead>Người đăng</TableHead>
                    <TableHead>Ngày đăng</TableHead>
                    <TableHead className="text-right">Thao tác</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {materials.map((m) => (
                    <TableRow key={m.id}>
                      <TableCell>
                        <div className="font-medium">{m.title}</div>
                        {m.description && (
                          <div className="text-xs text-muted-foreground">{m.description}</div>
                        )}
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        {m.uploadedByName || '—'}
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        <DateText value={m.createdAt} mode="datetime" />
                      </TableCell>
                      <TableCell className="text-right">
                        <div className="inline-flex items-center gap-2">
                          <a
                            href={m.fileUrl}
                            target="_blank"
                            rel="noreferrer"
                            className="inline-flex h-8 items-center gap-1 rounded-md border border-border px-2.5 text-xs font-medium hover:bg-accent"
                          >
                            Tải xuống
                            <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
                          </a>
                          <Button
                            variant="destructive"
                            size="sm"
                            onClick={() => setDeleteMaterialTarget(m)}
                          >
                            Xóa
                          </Button>
                        </div>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          )}
        </TabsContent>
      </Tabs>

      <CourseFormModal
        open={courseFormOpen}
        onOpenChange={setCourseFormOpen}
        course={course}
        teachers={teachers}
        onSaved={invalidateCourse}
      />

      <ChangeTeacherDialog
        open={changeTeacherOpen}
        onOpenChange={setChangeTeacherOpen}
        course={course}
        teachers={teachers}
        onSaved={invalidateCourse}
      />

      <LessonFormModal
        open={lessonModal.open}
        onOpenChange={(open) => setLessonModal((prev) => ({ ...prev, open }))}
        courseId={courseId}
        lesson={lessonModal.lesson}
        onSaved={invalidateCourse}
      />

      <GenerateLessonsModal
        open={genOpen}
        onOpenChange={setGenOpen}
        courseId={courseId}
        defaultSessions={course.totalSessions}
        onSaved={invalidateCourse}
      />

      <EnrollStudentsModal
        open={enrollOpen}
        onOpenChange={setEnrollOpen}
        courseId={courseId}
        enrolledIds={roster.map((s) => s.studentId)}
        onSaved={invalidateCourse}
      />

      <MaterialFormModal
        open={materialOpen}
        onOpenChange={setMaterialOpen}
        courseId={courseId}
        onSaved={invalidateCourse}
      />

      <SubmissionsModal
        open={Boolean(submissionsAssignmentId)}
        onOpenChange={(open) => !open && setSubmissionsAssignmentId(null)}
        assignmentId={submissionsAssignmentId}
      />

      <QuizResultsModal
        open={Boolean(quizResultsId)}
        onOpenChange={(open) => !open && setQuizResultsId(null)}
        quizId={quizResultsId}
      />

      <ConfirmDialog
        open={deleteCourseOpen}
        onOpenChange={setDeleteCourseOpen}
        title="Xóa lớp học"
        description={`Xóa vĩnh viễn lớp "${course.courseName}"? Nếu lớp đã có buổi học, học viên hoặc hóa đơn, hệ thống sẽ từ chối (409) và gợi ý chuyển sang Đã đóng (CLOSED).`}
        confirmLabel="Xóa lớp"
        variant="destructive"
        loading={busy}
        onConfirm={handleDeleteCourse}
      />

      <ConfirmDialog
        open={Boolean(cancelLessonTarget)}
        onOpenChange={(open) => !open && setCancelLessonTarget(null)}
        title="Hủy buổi học"
        description={
          cancelLessonTarget
            ? `Hủy buổi học lúc ${fmtTime(cancelLessonTarget.startTime)}? Học viên trong lớp sẽ nhận thông báo.`
            : ''
        }
        confirmLabel="Hủy buổi"
        variant="destructive"
        loading={busy}
        onConfirm={handleCancelLesson}
      />

      <ConfirmDialog
        open={Boolean(removeStudentTarget)}
        onOpenChange={(open) => !open && setRemoveStudentTarget(null)}
        title="Rút học viên khỏi lớp"
        description={
          removeStudentTarget
            ? `Rút ${removeStudentTarget.fullName} khỏi lớp ${course.courseName}? Lịch sử bài nộp và điểm danh vẫn được lưu giữ.`
            : ''
        }
        confirmLabel="Rút khỏi lớp"
        variant="destructive"
        loading={busy}
        onConfirm={handleRemoveStudent}
      />

      <ConfirmDialog
        open={Boolean(deleteMaterialTarget)}
        onOpenChange={(open) => !open && setDeleteMaterialTarget(null)}
        title="Xóa tài liệu"
        description={
          deleteMaterialTarget
            ? `Xóa tài liệu "${deleteMaterialTarget.title}" khỏi lớp học?`
            : ''
        }
        confirmLabel="Xóa tài liệu"
        variant="destructive"
        loading={busy}
        onConfirm={handleDeleteMaterial}
      />
    </div>
  );
}
