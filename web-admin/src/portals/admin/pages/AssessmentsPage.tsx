import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  CheckCircle2,
  ClipboardList,
  Clock,
  Eye,
  FileCheck2,
  Library,
  Loader2,
  Paperclip,
  RefreshCw,
  UserPlus,
  X,
  Zap,
} from 'lucide-react';
import { toast } from 'sonner';
import { assessmentsApi } from '@/api/endpoints/assessments';
import { coursesApi } from '@/api/endpoints/courses';
import { usersApi } from '@/api/endpoints/users';
import { queryKeys } from '@/api/query-keys';
import type { AssignmentDto, QuizBankItemDto, QuizDto, SharedTeacherDto } from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { DataTable, type DataColumn } from '@/components/shared/DataTable';
import { DateText } from '@/components/shared/DateText';
import { ErrorState } from '@/components/shared/ErrorState';
import { PageHeader } from '@/components/shared/PageHeader';
import { QuizPreviewDialog } from '@/components/shared/QuizPreviewDialog';
import { StatCard } from '@/components/shared/StatCard';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Checkbox } from '@/components/ui/checkbox';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { QuizResultsModal } from '../components/QuizResultsModal';
import { SubmissionsModal } from '../components/SubmissionsModal';

export function AssessmentsPage() {
  const qc = useQueryClient();
  const [tab, setTab] = React.useState('essay');
  const [courseId, setCourseId] = React.useState('');
  const [essaySort, setEssaySort] = React.useState('deadline_asc');
  const [submissionsId, setSubmissionsId] = React.useState<number | null>(null);
  const [quizId, setQuizId] = React.useState<number | null>(null);

  // Kho Quiz (Admin)
  const [bankGrade, setBankGrade] = React.useState('');
  const [bankSubject, setBankSubject] = React.useState('');
  const [previewQuizId, setPreviewQuizId] = React.useState<number | null>(null);
  const [shareTarget, setShareTarget] = React.useState<QuizBankItemDto | null>(null);
  const [selectedTeacherIds, setSelectedTeacherIds] = React.useState<number[]>([]);
  const [sharing, setSharing] = React.useState(false);
  const [revokeTarget, setRevokeTarget] = React.useState<{
    quiz: QuizBankItemDto;
    teacher: SharedTeacherDto;
  } | null>(null);
  const [revoking, setRevoking] = React.useState(false);

  const coursesQuery = useQuery({
    queryKey: queryKeys.courses({}),
    queryFn: () => coursesApi.list({}).then((r) => r.data),
  });

  const courses = coursesQuery.data ?? [];

  React.useEffect(() => {
    if (coursesQuery.isLoading) return;
    if (courses.length === 0) {
      if (courseId) setCourseId('');
      return;
    }
    if (!courseId || !courses.some((c) => String(c.id) === courseId)) {
      setCourseId(String(courses[0].id));
    }
  }, [coursesQuery.isLoading, courses, courseId]);

  const assignmentsQuery = useQuery({
    queryKey: queryKeys.courseAssignments(courseId || 0, essaySort),
    queryFn: () => assessmentsApi.courseAssignments(Number(courseId), essaySort).then((r) => r.data),
    enabled: Boolean(courseId) && tab === 'essay',
  });

  const quizzesQuery = useQuery({
    queryKey: queryKeys.courseQuizzes(courseId || 0),
    queryFn: () => assessmentsApi.courseQuizzes(Number(courseId)).then((r) => r.data),
    enabled: Boolean(courseId) && tab === 'quiz',
  });

  const bankQuery = useQuery({
    queryKey: queryKeys.adminQuizBank({
      gradeLevel: bankGrade.trim() || undefined,
      subject: bankSubject.trim() || undefined,
    }),
    queryFn: () =>
      assessmentsApi
        .adminBank({
          gradeLevel: bankGrade.trim() || undefined,
          subject: bankSubject.trim() || undefined,
        })
        .then((r) => r.data),
    enabled: tab === 'bank',
  });

  const teachersQuery = useQuery({
    queryKey: queryKeys.users({ role: 'TEACHER', status: 'ACTIVE' }),
    queryFn: () => usersApi.list({ role: 'TEACHER', status: 'ACTIVE' }).then((r) => r.data),
    enabled: Boolean(shareTarget),
  });

  const assignments = assignmentsQuery.data ?? [];
  const quizzes = quizzesQuery.data ?? [];

  const totalSubmitted = assignments.reduce((s, a) => s + (a.submittedCount ?? 0), 0);
  const totalGraded = assignments.reduce((s, a) => s + (a.gradedCount ?? 0), 0);
  const gradableSubmissions = assignments
    .filter((a) => a.graded !== false)
    .reduce((s, a) => s + (a.submittedCount ?? 0), 0);

  const openShareModal = (item: QuizBankItemDto) => {
    setShareTarget(item);
    setSelectedTeacherIds([]);
  };

  const toggleTeacher = (id: number) => {
    setSelectedTeacherIds((prev) =>
      prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]
    );
  };

  const handleShareSubmit = async () => {
    if (!shareTarget || selectedTeacherIds.length === 0) return;
    setSharing(true);
    try {
      await assessmentsApi.shareQuiz(shareTarget.id, selectedTeacherIds);
      toast.success(`Đã cấp quyền sử dụng đề "${shareTarget.title}"`);
      setShareTarget(null);
      void qc.invalidateQueries({ queryKey: ['admin', 'quizzes', 'bank'] });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể cấp quyền');
    } finally {
      setSharing(false);
    }
  };

  const handleRevokeShare = async () => {
    if (!revokeTarget) return;
    setRevoking(true);
    try {
      await assessmentsApi.revokeQuizShare(revokeTarget.quiz.id, revokeTarget.teacher.teacherId);
      toast.success(`Đã thu hồi quyền của ${revokeTarget.teacher.fullName}`);
      setRevokeTarget(null);
      void qc.invalidateQueries({ queryKey: ['admin', 'quizzes', 'bank'] });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể thu hồi quyền');
    } finally {
      setRevoking(false);
    }
  };

  const essayColumns: DataColumn<AssignmentDto>[] = [
    {
      key: 'title',
      header: 'Bài tập',
      cell: (a) => (
        <div>
          <div className="flex flex-wrap items-center gap-1.5">
            <span className="font-semibold text-foreground">{a.title}</span>
            {a.locked && <StatusBadge status="LOCKED" label="Đã khóa" />}
            {!a.allowLate && <StatusBadge status="CLOSED" label="Không nộp trễ" />}
          </div>
          {a.attachmentUrl && (
            <a
              href={a.attachmentUrl}
              target="_blank"
              rel="noreferrer"
              className="mt-0.5 inline-flex items-center gap-1 text-xs text-muted-foreground hover:text-foreground hover:underline"
            >
              <Paperclip className="h-3 w-3" aria-hidden="true" />
              Đề bài đính kèm
            </a>
          )}
        </div>
      ),
    },
    {
      key: 'deadline',
      header: 'Hạn nộp',
      cell: (a) => {
        const overdue = a.minutesLeft != null && a.minutesLeft < 0;
        return (
          <div className="inline-flex items-center gap-1.5 text-xs">
            <Clock className="h-3.5 w-3.5 text-muted-foreground" aria-hidden="true" />
            <DateText value={a.deadline} mode="datetime" />
            {overdue && <StatusBadge status="OVERDUE" label="Quá hạn" />}
          </div>
        );
      },
    },
    {
      key: 'progress',
      header: 'Tiến độ nộp',
      cell: (a) => {
        const total = a.totalStudents ?? 0;
        const sub = a.submittedCount ?? 0;
        const pct = total > 0 ? Math.round((sub * 100) / total) : 0;
        return (
          <div className="min-w-[150px] space-y-1">
            <div className="flex justify-between text-xs tabular-nums">
              <span className="font-semibold">
                {sub}/{total}
              </span>
              <span className="text-muted-foreground">{pct}%</span>
            </div>
            <div className="h-1.5 w-full overflow-hidden rounded-full bg-muted">
              <div className="h-full bg-primary" style={{ width: `${pct}%` }} />
            </div>
          </div>
        );
      },
    },
    {
      key: 'graded',
      header: 'Thang điểm / Đã chấm',
      cell: (a) =>
        a.graded === false ? (
          <StatusBadge status="CLOSED" label="Không chấm điểm" />
        ) : (
          <span className="text-xs font-medium tabular-nums">
            {a.gradedCount ?? 0} đã chấm · Thang {a.maxScore ?? 10}
          </span>
        ),
    },
    {
      key: 'actions',
      header: <span className="sr-only">Chi tiết</span>,
      headerClassName: 'text-right',
      className: 'text-right',
      cell: (a) => (
        <Button variant="outline" size="sm" onClick={() => setSubmissionsId(a.id)}>
          <Eye className="h-4 w-4" aria-hidden="true" />
          Xem bài nộp
        </Button>
      ),
    },
  ];

  const quizColumns: DataColumn<QuizDto>[] = [
    {
      key: 'title',
      header: 'Tên bài Quiz',
      cell: (q) => (
        <div className="flex flex-wrap items-center gap-1.5">
          <span className="font-semibold">{q.title}</span>
          <StatusBadge status={q.mode === 'PRACTICE' ? 'PRACTICE' : 'EXAM'} />
        </div>
      ),
    },
    {
      key: 'questions',
      header: 'Số câu',
      headerClassName: 'text-center',
      className: 'text-center font-semibold tabular-nums',
      cell: (q) => q.questionCount,
    },
    {
      key: 'duration',
      header: 'Thời lượng',
      headerClassName: 'text-center',
      className: 'text-center tabular-nums',
      cell: (q) => (q.durationMinutes != null ? `${q.durationMinutes} phút` : 'Không giới hạn'),
    },
    {
      key: 'window',
      header: 'Thời gian mở – đóng',
      cell: (q) => (
        <div className="text-xs text-muted-foreground">
          <div>
            Mở: {q.startTime ? <DateText value={q.startTime} mode="datetime" /> : 'Ngay khi xuất bản'}
          </div>
          <div>
            Đóng: <DateText value={q.endTime} mode="datetime" />
          </div>
        </div>
      ),
    },
    {
      key: 'status',
      header: 'Trạng thái',
      cell: (q) => <StatusBadge status={q.published ? 'PUBLISHED' : 'DRAFT'} />,
    },
    {
      key: 'actions',
      header: <span className="sr-only">Thống kê</span>,
      headerClassName: 'text-right',
      className: 'text-right',
      cell: (q) => (
        <Button
          variant="outline"
          size="sm"
          disabled={!q.published}
          onClick={() => setQuizId(q.id)}
        >
          <Eye className="h-4 w-4" aria-hidden="true" />
          Xem phổ điểm &amp; thống kê
        </Button>
      ),
    },
  ];

  const bankColumns: DataColumn<QuizBankItemDto>[] = [
    {
      key: 'title',
      header: 'Đề mẫu trong Kho',
      cell: (b) => (
        <div className="min-w-[180px] space-y-1">
          <div className="font-semibold text-foreground">{b.title}</div>
          <div className="flex flex-wrap items-center gap-1.5 text-xs text-muted-foreground">
            {b.gradeLevel && <StatusBadge status="INFO" label={`Khối ${b.gradeLevel}`} tone="info" />}
            {b.subject && <StatusBadge status="NEUTRAL" label={b.subject} tone="neutral" />}
            <span className="tabular-nums">
              {b.questionCount} câu · {b.durationMinutes} phút
            </span>
          </div>
        </div>
      ),
    },
    {
      key: 'author',
      header: 'Tác giả',
      cell: (b) => (
        <div>
          <div className="text-sm font-medium">{b.createdByName || 'Trung tâm'}</div>
          <DateText value={b.createdAt} className="text-xs text-muted-foreground" />
        </div>
      ),
    },
    {
      key: 'shares',
      header: 'Giảng viên được cấp quyền',
      cell: (b) =>
        b.sharedWith.length === 0 ? (
          <span className="text-xs text-muted-foreground">Chưa chia sẻ</span>
        ) : (
          <div className="flex flex-wrap gap-1.5 max-w-md">
            {b.sharedWith.map((st) => (
              <span
                key={st.teacherId}
                className="inline-flex items-center gap-1 rounded-full border border-border bg-muted px-2.5 py-0.5 text-xs font-medium"
              >
                <span>{st.fullName}</span>
                <button
                  type="button"
                  aria-label={`Thu hồi quyền của ${st.fullName}`}
                  onClick={() => setRevokeTarget({ quiz: b, teacher: st })}
                  className="rounded-full p-0.5 text-muted-foreground hover:bg-destructive/15 hover:text-destructive cursor-pointer"
                >
                  <X className="h-3 w-3" aria-hidden="true" />
                </button>
              </span>
            ))}
          </div>
        ),
    },
    {
      key: 'actions',
      header: <span className="sr-only">Thao tác</span>,
      headerClassName: 'text-right',
      className: 'text-right',
      cell: (b) => (
        <div className="inline-flex items-center justify-end gap-1.5">
          <Button variant="outline" size="sm" onClick={() => setPreviewQuizId(b.id)}>
            <Eye className="h-4 w-4" aria-hidden="true" />
            Xem trước đề
          </Button>
          <Button size="sm" onClick={() => openShareModal(b)}>
            <UserPlus className="h-4 w-4" aria-hidden="true" />
            Cấp quyền GV
          </Button>
        </div>
      ),
    },
  ];

  const availableTeachers = React.useMemo(() => {
    if (!shareTarget) return [];
    const existingIds = new Set(shareTarget.sharedWith.map((t) => t.teacherId));
    return (teachersQuery.data ?? []).filter(
      (t) => !existingIds.has(t.id) && t.id !== shareTarget.createdById
    );
  }, [shareTarget, teachersQuery.data]);

  return (
    <div className="space-y-6">
      <PageHeader
        title="Bài tập & Quiz"
        description="Theo dõi tiến độ nộp bài tự luận, phổ điểm Quiz theo lớp và quản lý phân quyền Kho Quiz."
        actions={
          tab !== 'bank' ? (
            <div className="w-72">
              <Select value={courseId} onValueChange={setCourseId}>
                <SelectTrigger aria-label="Chọn lớp học">
                  <SelectValue placeholder="Chọn lớp học" />
                </SelectTrigger>
                <SelectContent>
                  {courses.map((c) => (
                    <SelectItem key={c.id} value={String(c.id)}>
                      {c.courseName} — {c.teacherName}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          ) : undefined
        }
      />

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList>
          <TabsTrigger value="essay">
            <ClipboardList className="mr-1.5 h-4 w-4" aria-hidden="true" />
            Bài tập tự luận
          </TabsTrigger>
          <TabsTrigger value="quiz">
            <Zap className="mr-1.5 h-4 w-4" aria-hidden="true" />
            Bài Quiz
          </TabsTrigger>
          <TabsTrigger value="bank">
            <Library className="mr-1.5 h-4 w-4" aria-hidden="true" />
            Kho Quiz
          </TabsTrigger>
        </TabsList>

        <TabsContent value="essay" className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="grid flex-1 grid-cols-1 gap-4 sm:grid-cols-3">
              <StatCard label="Bài tập đã giao" value={assignments.length} icon={ClipboardList} />
              <StatCard label="Lượt nộp bài" value={totalSubmitted} icon={FileCheck2} />
              <StatCard
                label="Đã chấm điểm"
                value={totalGraded}
                hint={`còn ${Math.max(0, gradableSubmissions - totalGraded)} bài chờ chấm`}
                icon={CheckCircle2}
              />
            </div>
            <div className="w-56">
              <Select value={essaySort} onValueChange={setEssaySort}>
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
          </div>

          {assignmentsQuery.isError ? (
            <ErrorState
              message={assignmentsQuery.error.message}
              onRetry={() => void assignmentsQuery.refetch()}
            />
          ) : (
            <DataTable
              data={assignments}
              columns={essayColumns}
              rowKey={(a) => a.id}
              loading={assignmentsQuery.isLoading}
              stickyFirstCol
              stickyLastCol
              emptyTitle="Lớp này chưa có bài tập tự luận"
            />
          )}
        </TabsContent>

        <TabsContent value="quiz" className="space-y-4">
          {quizzesQuery.isError ? (
            <ErrorState
              message={quizzesQuery.error.message}
              onRetry={() => void quizzesQuery.refetch()}
            />
          ) : (
            <DataTable
              data={quizzes}
              columns={quizColumns}
              rowKey={(q) => q.id}
              loading={quizzesQuery.isLoading}
              stickyFirstCol
              stickyLastCol
              emptyTitle="Lớp này chưa có bài Quiz nào"
            />
          )}
        </TabsContent>

        <TabsContent value="bank" className="space-y-4">
          <div className="flex flex-wrap items-center gap-2">
            <Input
              value={bankGrade}
              onChange={(e) => setBankGrade(e.target.value)}
              placeholder="Lọc theo Khối lớp (VD: 12)"
              className="w-48"
            />
            <Input
              value={bankSubject}
              onChange={(e) => setBankSubject(e.target.value)}
              placeholder="Lọc theo Môn học (VD: Toán)"
              className="w-52"
            />
            <Button
              variant="outline"
              size="icon"
              aria-label="Làm mới Kho Quiz"
              onClick={() => void bankQuery.refetch()}
            >
              <RefreshCw
                className={`h-4 w-4 ${bankQuery.isFetching ? 'animate-spin' : ''}`}
                aria-hidden="true"
              />
            </Button>
          </div>

          {bankQuery.isError ? (
            <ErrorState
              message={bankQuery.error.message}
              onRetry={() => void bankQuery.refetch()}
            />
          ) : (
            <DataTable
              data={bankQuery.data ?? []}
              columns={bankColumns}
              rowKey={(b) => b.id}
              loading={bankQuery.isLoading}
              stickyFirstCol
              stickyLastCol
              emptyTitle="Kho Quiz hiện chưa có đề mẫu nào"
              emptyDescription="Giảng viên có thể lưu đề vào Kho Quiz từ trình soạn thảo để Admin chia sẻ dùng chung."
            />
          )}
        </TabsContent>
      </Tabs>

      <SubmissionsModal
        open={Boolean(submissionsId)}
        onOpenChange={(open) => !open && setSubmissionsId(null)}
        assignmentId={submissionsId}
      />

      <QuizResultsModal
        open={Boolean(quizId)}
        onOpenChange={(open) => !open && setQuizId(null)}
        quizId={quizId}
      />

      <QuizPreviewDialog
        open={Boolean(previewQuizId)}
        onOpenChange={(open) => !open && setPreviewQuizId(null)}
        quizId={previewQuizId}
      />

      {/* Cấp quyền cho Giảng viên */}
      <Dialog open={Boolean(shareTarget)} onOpenChange={(open) => !open && setShareTarget(null)}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>Cấp quyền sử dụng đề mẫu</DialogTitle>
            <DialogDescription>
              {shareTarget
                ? `Chọn giảng viên được phép clone đề "${shareTarget.title}" về lớp của họ.`
                : ''}
            </DialogDescription>
          </DialogHeader>

          <div className="mt-4 space-y-3">
            <div className="max-h-64 overflow-y-auto divide-y divide-border rounded-md border border-border">
              {teachersQuery.isLoading ? (
                <div className="py-8 text-center text-xs text-muted-foreground">Đang tải...</div>
              ) : availableTeachers.length === 0 ? (
                <div className="py-8 text-center text-xs text-muted-foreground">
                  Không còn giảng viên nào chưa được cấp quyền.
                </div>
              ) : (
                availableTeachers.map((t) => {
                  const checked = selectedTeacherIds.includes(t.id);
                  return (
                    <div
                      key={t.id}
                      onClick={() => toggleTeacher(t.id)}
                      className="flex items-center gap-3 px-3.5 py-2.5 hover:bg-muted/50 cursor-pointer"
                    >
                      <Checkbox
                        checked={checked}
                        onCheckedChange={() => toggleTeacher(t.id)}
                        onClick={(e) => e.stopPropagation()}
                      />
                      <div className="min-w-0 flex-1">
                        <div className="truncate text-sm font-medium">{t.fullName}</div>
                        <div className="truncate text-xs text-muted-foreground">{t.email}</div>
                      </div>
                    </div>
                  );
                })
              )}
            </div>

            <DialogFooter>
              <Button variant="outline" onClick={() => setShareTarget(null)}>
                Hủy
              </Button>
              <Button
                disabled={sharing || selectedTeacherIds.length === 0}
                onClick={() => void handleShareSubmit()}
              >
                {sharing && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                Cấp quyền ({selectedTeacherIds.length})
              </Button>
            </DialogFooter>
          </div>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(revokeTarget)}
        onOpenChange={(open) => !open && setRevokeTarget(null)}
        title="Thu hồi quyền sử dụng đề mẫu"
        description={
          revokeTarget
            ? `Thu hồi quyền sử dụng đề "${revokeTarget.quiz.title}" của giảng viên ${revokeTarget.teacher.fullName}? Các bản sao đã clone về lớp trước đó không bị ảnh hưởng.`
            : ''
        }
        confirmLabel="Thu hồi quyền"
        variant="destructive"
        loading={revoking}
        onConfirm={handleRevokeShare}
      />
    </div>
  );
}
