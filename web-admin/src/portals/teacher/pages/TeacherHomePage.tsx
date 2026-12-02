import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowRight,
  BookOpen,
  CalendarCheck,
  CalendarOff,
  Clock,
  FilePenLine,
  MapPin,
  QrCode,
  Sparkles,
  Users,
} from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { attendanceApi } from '@/api/endpoints/attendance';
import { teacherApi } from '@/api/endpoints/teacher';
import { queryKeys } from '@/api/query-keys';
import type { LessonSummaryDto } from '@/api/types';
import { useAuth } from '@/auth/AuthProvider';
import { DateText } from '@/components/shared/DateText';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatCard } from '@/components/shared/StatCard';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Skeleton } from '@/components/ui/skeleton';
import { fmtTime, formatVietnameseToday } from '@/lib/format';
import { ProjectorAttendanceDialog } from '../components/ProjectorAttendanceDialog';

export function TeacherHomePage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const qc = useQueryClient();

  const [projectorSessionId, setProjectorSessionId] = React.useState<number | null>(null);
  const [openingLessonId, setOpeningLessonId] = React.useState<number | null>(null);

  const homeQuery = useQuery({
    queryKey: queryKeys.teacherHome,
    queryFn: () => teacherApi.home().then((r) => r.data),
  });

  const coursesQuery = useQuery({
    queryKey: queryKeys.teacherCourses,
    queryFn: () => teacherApi.myCourses().then((r) => r.data),
  });

  const tasksQuery = useQuery({
    queryKey: queryKeys.teacherTasks,
    queryFn: () => teacherApi.tasks().then((r) => r.data),
  });

  const handleOpenAttendance = async (lesson: LessonSummaryDto) => {
    setOpeningLessonId(lesson.lessonId);
    try {
      const existing = await attendanceApi.sessions(lesson.courseId).then((r) => r.data);
      const openSession = existing.find(
        (s) => s.open && (s.lessonId === lesson.lessonId || s.lessonId == null)
      );
      if (openSession) {
        setProjectorSessionId(openSession.id);
        return;
      }
      const created = await attendanceApi
        .createSession({ courseId: lesson.courseId, lessonId: lesson.lessonId, durationMinutes: 15 })
        .then((r) => r.data);
      toast.success(`Đã mở phiên điểm danh cho lớp ${lesson.courseName}`);
      void qc.invalidateQueries({ queryKey: ['attendance'] });
      setProjectorSessionId(created.id);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể mở phiên điểm danh');
    } finally {
      setOpeningLessonId(null);
    }
  };

  if (homeQuery.isError) {
    return (
      <ErrorState
        message={homeQuery.error.message}
        onRetry={() => void homeQuery.refetch()}
      />
    );
  }

  const home = homeQuery.data;
  const courses = coursesQuery.data ?? [];
  const draftQuizzes = (tasksQuery.data ?? []).filter(
    (t) => t.type === 'QUIZ' && !t.published
  );

  return (
    <div className="space-y-6">
      <PageHeader
        title={`Xin chào thầy/cô ${home?.user.fullName ?? user?.fullName ?? ''}`}
        description={`${formatVietnameseToday()} · Chúc thầy/cô một ngày giảng dạy hiệu quả.`}
      />

      {/* 3 thẻ số liệu nhanh */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <StatCard
          label="Ca dạy hôm nay"
          value={home?.todayLessons.length ?? 0}
          hint={`${home?.lessonsThisMonth ?? 0} buổi trong tháng`}
          icon={CalendarCheck}
          loading={homeQuery.isLoading}
        />
        <StatCard
          label="Bài tự luận chờ chấm"
          value={home?.pendingGradingCount ?? 0}
          hint="Bấm để vào màn chấm bài"
          icon={FilePenLine}
          loading={homeQuery.isLoading}
        />
        <StatCard
          label="Đơn xin nghỉ chờ duyệt"
          value={home?.pendingLeaveCount ?? 0}
          hint="Cần phản hồi cho học viên"
          icon={CalendarOff}
          loading={homeQuery.isLoading}
        />
      </div>

      {/* Lịch dạy hôm nay + Hộp việc cần xử lý */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <Card className="lg:col-span-7">
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <Clock className="h-4 w-4 text-primary" aria-hidden="true" />
              Lịch dạy hôm nay
            </CardTitle>
            <CardDescription>
              Mở điểm danh QR/PIN trực tiếp để chiếu lên màn hình lớp học.
            </CardDescription>
          </CardHeader>
          <CardContent>
            {homeQuery.isLoading ? (
              <div className="space-y-3">
                <Skeleton className="h-20 w-full" />
                <Skeleton className="h-20 w-full" />
              </div>
            ) : !home?.todayLessons.length ? (
              <EmptyState
                icon={CalendarCheck}
                title="Hôm nay thầy/cô không có ca dạy"
                description={
                  home?.nextLesson
                    ? `Buổi sắp tới: ${home.nextLesson.courseName} (${fmtTime(home.nextLesson.startTime)})`
                    : 'Kiểm tra tuần dạy tại mục Lịch dạy & Lương.'
                }
                className="py-8"
              />
            ) : (
              <div className="space-y-3">
                {home.todayLessons.map((l) => (
                  <div
                    key={l.lessonId}
                    className="flex flex-col gap-3 rounded-lg border border-border bg-background/60 p-4 sm:flex-row sm:items-center sm:justify-between"
                  >
                    <div className="space-y-1 min-w-0">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="font-heading text-sm font-bold text-primary tabular-nums">
                          {fmtTime(l.startTime)} – {fmtTime(l.endTime)}
                        </span>
                        {l.ongoing && (
                          <StatusBadge status="ACTIVE" label="Đang diễn ra" />
                        )}
                      </div>
                      <button
                        type="button"
                        onClick={() => navigate(`/teacher/courses/${l.courseId}`)}
                        className="text-left font-heading text-base font-semibold text-foreground hover:text-primary hover:underline cursor-pointer"
                      >
                        {l.courseName}
                      </button>
                      <div className="flex flex-wrap items-center gap-3 text-xs text-muted-foreground">
                        <span className="inline-flex items-center gap-1">
                          <MapPin className="h-3.5 w-3.5" aria-hidden="true" />
                          {l.room || 'Chưa xếp phòng'}
                        </span>
                        {l.studentCount != null && (
                          <span className="inline-flex items-center gap-1 tabular-nums">
                            <Users className="h-3.5 w-3.5" aria-hidden="true" />
                            {l.studentCount} học viên
                          </span>
                        )}
                        {l.topic && <span className="truncate">· {l.topic}</span>}
                      </div>
                    </div>

                    <Button
                      size="sm"
                      className="shrink-0"
                      disabled={openingLessonId === l.lessonId}
                      onClick={() => void handleOpenAttendance(l)}
                    >
                      <QrCode className="h-4 w-4" aria-hidden="true" />
                      Mở điểm danh QR/PIN
                    </Button>
                  </div>
                ))}
              </div>
            )}
          </CardContent>
        </Card>

        {/* Hộp việc cần xử lý */}
        <Card className="lg:col-span-5">
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <Sparkles className="h-4 w-4 text-primary" aria-hidden="true" />
              Hộp việc cần xử lý
            </CardTitle>
            <CardDescription>Bài nộp mới, đơn xin nghỉ và đề Quiz đang nháp</CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            {homeQuery.isLoading ? (
              <Skeleton className="h-48 w-full" />
            ) : (
              <>
                {(home?.pendingLeaveCount ?? 0) > 0 && (
                  <button
                    type="button"
                    onClick={() => navigate('/teacher/leave')}
                    className="flex w-full items-center justify-between rounded-lg border border-[#FEDF89] bg-[#FFFAEB] px-3.5 py-2.5 text-left text-xs font-semibold text-[#B54708] hover:opacity-90 cursor-pointer"
                  >
                    <span>
                      Có <strong className="tabular-nums">{home?.pendingLeaveCount}</strong> đơn xin nghỉ đang chờ duyệt
                    </span>
                    <ArrowRight className="h-4 w-4" aria-hidden="true" />
                  </button>
                )}

                <div className="space-y-2">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                      Bài nộp tự luận mới
                    </span>
                    <button
                      type="button"
                      onClick={() => navigate('/teacher/grading')}
                      className="text-xs font-medium text-primary hover:underline cursor-pointer"
                    >
                      Chấm tất cả
                    </button>
                  </div>

                  {!home?.recentSubmissions.length ? (
                    <p className="rounded-md border border-dashed border-border py-4 text-center text-xs text-muted-foreground">
                      Không có bài nộp nào chờ chấm.
                    </p>
                  ) : (
                    <div className="divide-y divide-border rounded-md border border-border">
                      {home.recentSubmissions.map((s) => (
                        <button
                          key={s.submissionId}
                          type="button"
                          onClick={() =>
                            navigate(`/teacher/grading?assignmentId=${s.assignmentId}`)
                          }
                          className="flex w-full items-center justify-between gap-2 px-3 py-2 text-left text-xs hover:bg-muted/50 cursor-pointer"
                        >
                          <div className="min-w-0">
                            <div className="truncate font-semibold text-foreground">
                              {s.studentName} · {s.assignmentTitle}
                            </div>
                            <div className="truncate text-muted-foreground">
                              {s.courseName} · <DateText value={s.submittedAt} mode="datetime" />
                            </div>
                          </div>
                          {s.late && <StatusBadge status="LATE" label="Muộn" />}
                        </button>
                      ))}
                    </div>
                  )}
                </div>

                {draftQuizzes.length > 0 && (
                  <div className="space-y-2">
                    <div className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                      Quiz đang ở trạng thái Nháp
                    </div>
                    <div className="divide-y divide-border rounded-md border border-border">
                      {draftQuizzes.slice(0, 4).map((q) => (
                        <button
                          key={q.id}
                          type="button"
                          onClick={() => navigate(`/teacher/quizzes/${q.id}/edit`)}
                          className="flex w-full items-center justify-between gap-2 px-3 py-2 text-left text-xs hover:bg-muted/50 cursor-pointer"
                        >
                          <div className="min-w-0">
                            <div className="truncate font-semibold text-foreground">{q.title}</div>
                            <div className="truncate text-muted-foreground">{q.courseName}</div>
                          </div>
                          <StatusBadge status="DRAFT" />
                        </button>
                      ))}
                    </div>
                  </div>
                )}
              </>
            )}
          </CardContent>
        </Card>
      </div>

      {/* Lớp đang phụ trách */}
      <Card>
        <CardHeader className="flex flex-row items-center justify-between space-y-0">
          <div>
            <CardTitle className="flex items-center gap-2">
              <BookOpen className="h-4 w-4 text-primary" aria-hidden="true" />
              Lớp đang phụ trách
            </CardTitle>
            <CardDescription>Bấm vào lớp để điểm danh, đăng tài liệu, giao bài tập và Quiz</CardDescription>
          </div>
          <Button variant="outline" size="sm" onClick={() => navigate('/teacher/courses')}>
            Xem tất cả
          </Button>
        </CardHeader>
        <CardContent>
          {coursesQuery.isLoading ? (
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
              <Skeleton className="h-28 w-full" />
              <Skeleton className="h-28 w-full" />
              <Skeleton className="h-28 w-full" />
            </div>
          ) : courses.length === 0 ? (
            <EmptyState
              icon={BookOpen}
              title="Bạn chưa được phân công lớp học nào"
              className="py-8"
            />
          ) : (
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {courses.map((c) => (
                <button
                  key={c.id}
                  type="button"
                  onClick={() => navigate(`/teacher/courses/${c.id}`)}
                  className="flex flex-col justify-between rounded-lg border border-border bg-background/50 p-4 text-left transition-colors hover:border-primary/50 hover:bg-accent/40 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring cursor-pointer"
                >
                  <div className="flex items-start justify-between gap-2">
                    <div className="font-heading text-base font-semibold text-foreground">
                      {c.courseName}
                    </div>
                    <StatusBadge status={c.status} />
                  </div>
                  <div className="mt-4 flex items-center justify-between text-xs text-muted-foreground tabular-nums">
                    <span>{c.studentCount} học viên</span>
                    <span>
                      {c.heldCount}/{c.totalSessions ?? c.lessonCount} buổi
                    </span>
                  </div>
                </button>
              ))}
            </div>
          )}
        </CardContent>
      </Card>

      <ProjectorAttendanceDialog
        open={Boolean(projectorSessionId)}
        onOpenChange={(open) => !open && setProjectorSessionId(null)}
        sessionId={projectorSessionId}
      />
    </div>
  );
}
