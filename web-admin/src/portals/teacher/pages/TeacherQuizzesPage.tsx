import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  BarChart3,
  CalendarClock,
  ClipboardList,
  Library,
  Pencil,
  Plus,
  RefreshCw,
  Trash2,
  Upload,
} from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { assessmentsApi } from '@/api/endpoints/assessments';
import { teacherApi } from '@/api/endpoints/teacher';
import { queryKeys } from '@/api/query-keys';
import type { QuizDto, QuizMode } from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { DataTable, type DataColumn } from '@/components/shared/DataTable';
import { DateText } from '@/components/shared/DateText';
import { ErrorState } from '@/components/shared/ErrorState';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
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
import { Switch } from '@/components/ui/switch';
import { QuizImportWizard } from '../components/QuizImportWizard';
import { QuizResultsDialog } from '../components/QuizResultsDialog';

export function TeacherQuizzesPage() {
  const navigate = useNavigate();
  const qc = useQueryClient();

  const [courseFilter, setCourseFilter] = React.useState('ALL');
  const [statusFilter, setStatusFilter] = React.useState<'ALL' | 'DRAFT' | 'PUBLISHED'>('ALL');
  const [importOpen, setImportOpen] = React.useState(false);
  const [createOpen, setCreateOpen] = React.useState(false);
  const [newCourseId, setNewCourseId] = React.useState('');
  const [newTitle, setNewTitle] = React.useState('');
  const [newMode, setNewMode] = React.useState<QuizMode>('EXAM');
  const [newDuration, setNewDuration] = React.useState('45');
  const [newShuffleEnabled, setNewShuffleEnabled] = React.useState(false);
  const [creating, setCreating] = React.useState(false);

  const [resultsQuizId, setResultsQuizId] = React.useState<number | null>(null);
  const [deleteTarget, setDeleteTarget] = React.useState<QuizDto | null>(null);
  const [deleting, setDeleting] = React.useState(false);
  const [deadlineTarget, setDeadlineTarget] = React.useState<QuizDto | null>(null);
  const [deadlineValue, setDeadlineValue] = React.useState('');
  const [savingDeadline, setSavingDeadline] = React.useState(false);

  const coursesQuery = useQuery({
    queryKey: queryKeys.teacherCourses,
    queryFn: () => teacherApi.myCourses().then((r) => r.data),
  });

  const courses = coursesQuery.data ?? [];

  React.useEffect(() => {
    if (coursesQuery.isLoading) return;
    if (courses.length === 0) {
      if (newCourseId) setNewCourseId('');
      if (courseFilter !== 'ALL') setCourseFilter('ALL');
      return;
    }
    if (!newCourseId || !courses.some((c) => String(c.id) === newCourseId)) {
      setNewCourseId(String(courses[0].id));
    }
    if (courseFilter !== 'ALL' && !courses.some((c) => String(c.id) === courseFilter)) {
      setCourseFilter('ALL');
    }
  }, [coursesQuery.isLoading, courses, newCourseId, courseFilter]);

  const quizzesQuery = useQuery({
    queryKey: ['teacher', 'quizzes', courseFilter, courses.map((c) => c.id)],
    queryFn: async () => {
      const targetCourses =
        courseFilter === 'ALL'
          ? courses
          : courses.filter((c) => String(c.id) === courseFilter);
      const lists = await Promise.all(
        targetCourses.map((c) => assessmentsApi.courseQuizzes(c.id).then((r) => r.data))
      );
      return lists.flat().sort((a, b) => b.createdAt.localeCompare(a.createdAt));
    },
    enabled: courses.length > 0,
  });

  const quizzes = React.useMemo(() => {
    const all = quizzesQuery.data ?? [];
    if (statusFilter === 'ALL') return all;
    return all.filter((q) => (statusFilter === 'PUBLISHED' ? q.published : !q.published));
  }, [quizzesQuery.data, statusFilter]);

  const handleCreateQuiz = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newCourseId || !newTitle.trim()) return;
    if (newMode === 'EXAM' && (!newDuration.trim() || Number(newDuration) < 1)) {
      toast.error('Đề kiểm tra bắt buộc đặt thời lượng làm bài');
      return;
    }
    setCreating(true);
    try {
      const res = await assessmentsApi.createQuiz(Number(newCourseId), {
        title: newTitle.trim(),
        mode: newMode,
        durationMinutes: newDuration.trim() ? Number(newDuration) : null,
        shuffleEnabled: newShuffleEnabled,
        questions: [],
      });
      toast.success('Đã tạo đề Quiz nháp');
      setCreateOpen(false);
      setNewTitle('');
      setNewShuffleEnabled(false);
      void qc.invalidateQueries({ queryKey: ['teacher', 'quizzes'] });
      void qc.invalidateQueries({ queryKey: queryKeys.courseQuizzes(Number(newCourseId)) });
      navigate(`/teacher/quizzes/${res.data.id}/edit`);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể tạo Quiz');
    } finally {
      setCreating(false);
    }
  };

  const handleDeleteQuiz = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    try {
      await assessmentsApi.deleteQuiz(deleteTarget.id);
      toast.success(`Đã xóa quiz "${deleteTarget.title}"`);
      setDeleteTarget(null);
      void qc.invalidateQueries({ queryKey: ['teacher', 'quizzes'] });
      void qc.invalidateQueries({ queryKey: queryKeys.teacherTasks });
      if (deleteTarget.courseId) {
        void qc.invalidateQueries({ queryKey: queryKeys.courseQuizzes(deleteTarget.courseId) });
      }
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể xóa quiz');
    } finally {
      setDeleting(false);
    }
  };

  const openDeadlineDialog = (q: QuizDto) => {
    setDeadlineTarget(q);
    setDeadlineValue(q.endTime ? q.endTime.slice(0, 16) : '');
  };

  const handleSaveDeadline = async (clear = false) => {
    if (!deadlineTarget) return;
    if (!clear && !deadlineValue.trim()) {
      toast.error('Vui lòng chọn thời hạn đóng mới hoặc bấm Xóa hạn nộp');
      return;
    }
    setSavingDeadline(true);
    try {
      const nextEnd = clear ? null : deadlineValue.trim();
      await assessmentsApi.updateQuizDeadline(deadlineTarget.id, nextEnd);
      toast.success(clear ? 'Đã bỏ giới hạn hạn nộp của Quiz' : 'Đã cập nhật hạn nộp mới cho Quiz');
      setDeadlineTarget(null);
      void qc.invalidateQueries({ queryKey: ['teacher', 'quizzes'] });
      void qc.invalidateQueries({ queryKey: queryKeys.teacherTasks });
      if (deadlineTarget.courseId) {
        void qc.invalidateQueries({ queryKey: queryKeys.courseQuizzes(deadlineTarget.courseId) });
      }
      void qc.invalidateQueries({ queryKey: queryKeys.quizPreview(deadlineTarget.id) });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể cập nhật hạn nộp');
    } finally {
      setSavingDeadline(false);
    }
  };

  const columns: DataColumn<QuizDto>[] = [
    {
      key: 'title',
      header: 'Tên bài Quiz',
      cell: (q) => (
        <div className="min-w-[180px]">
          <div className="flex flex-wrap items-center gap-1.5">
            <button
              type="button"
              onClick={() => navigate(`/teacher/quizzes/${q.id}/edit`)}
              className="text-left font-semibold text-foreground hover:text-primary hover:underline cursor-pointer"
            >
              {q.title}
            </button>
            <StatusBadge status={q.mode === 'PRACTICE' ? 'PRACTICE' : 'EXAM'} />
            {q.shuffleEnabled && (
              <span className="inline-flex items-center rounded-full bg-primary/10 px-2 py-0.5 text-[11px] font-semibold text-primary">
                Xáo đề
              </span>
            )}
          </div>
          <div className="text-xs text-muted-foreground">{q.courseName || 'Đề mẫu'}</div>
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
      header: <span className="sr-only">Thao tác</span>,
      headerClassName: 'text-right',
      className: 'text-right',
      cell: (q) => (
        <div className="inline-flex items-center justify-end gap-1.5">
          <Button
            variant="outline"
            size="sm"
            onClick={() => navigate(`/teacher/quizzes/${q.id}/edit`)}
          >
            <Pencil className="h-4 w-4" aria-hidden="true" />
            Soạn thảo
          </Button>
          {q.published && (
            <>
              <Button
                variant="outline"
                size="sm"
                onClick={() => openDeadlineDialog(q)}
                title="Sửa hạn nộp"
              >
                <CalendarClock className="h-4 w-4" aria-hidden="true" />
                Hạn nộp
              </Button>
              <Button size="sm" onClick={() => setResultsQuizId(q.id)}>
                <BarChart3 className="h-4 w-4" aria-hidden="true" />
                Kết quả
              </Button>
            </>
          )}
          <Button
            variant="destructive"
            size="icon"
            aria-label={`Xóa quiz ${q.title}`}
            onClick={() => setDeleteTarget(q)}
          >
            <Trash2 className="h-4 w-4" aria-hidden="true" />
          </Button>
        </div>
      ),
    },
  ];

  return (
      <div className="space-y-6">
        <PageHeader
          title="Quiz & Kho đề"
          description="Tạo đề thi 3 dạng THPT, import Excel/LaTeX/Word và xem trước công thức KaTeX chuẩn mobile."
          actions={
            <>
              <Button
                variant="outline"
                size="sm"
                onClick={() => navigate('/teacher/quizzes/bank')}
              >
                <Library className="h-4 w-4" aria-hidden="true" />
                Kho Quiz dùng chung
              </Button>
              <Button variant="outline" size="sm" onClick={() => setImportOpen(true)}>
                <Upload className="h-4 w-4" aria-hidden="true" />
                Import đề (.xlsx/.tex/.docx)
              </Button>
              <Button size="sm" onClick={() => setCreateOpen(true)}>
                <Plus className="h-4 w-4" aria-hidden="true" />
                Tạo Quiz mới
              </Button>
            </>
          }
        />

        <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
          <div className="w-full sm:w-64">
            <Select value={courseFilter} onValueChange={setCourseFilter}>
              <SelectTrigger aria-label="Lọc theo lớp học">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">Tất cả lớp của tôi</SelectItem>
                {courses.map((c) => (
                  <SelectItem key={c.id} value={String(c.id)}>
                    {c.courseName}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>

          <div className="w-full sm:w-48">
            <Select
              value={statusFilter}
              onValueChange={(v) => setStatusFilter(v as 'ALL' | 'DRAFT' | 'PUBLISHED')}
            >
              <SelectTrigger aria-label="Lọc trạng thái">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">Mọi trạng thái</SelectItem>
                <SelectItem value="DRAFT">Bản nháp</SelectItem>
                <SelectItem value="PUBLISHED">Đã xuất bản</SelectItem>
              </SelectContent>
            </Select>
          </div>

          <Button
            variant="outline"
            size="icon"
            aria-label="Làm mới danh sách Quiz"
            onClick={() => void quizzesQuery.refetch()}
          >
            <RefreshCw
              className={`h-4 w-4 ${quizzesQuery.isFetching ? 'animate-spin' : ''}`}
              aria-hidden="true"
            />
          </Button>
        </div>

        {quizzesQuery.isError ? (
          <ErrorState
            message={quizzesQuery.error.message}
            onRetry={() => void quizzesQuery.refetch()}
          />
        ) : (
          <DataTable
            data={quizzes}
            columns={columns}
            rowKey={(q) => q.id}
            loading={coursesQuery.isLoading || quizzesQuery.isLoading}
            stickyFirstCol
            stickyLastCol
            emptyTitle="Chưa có bài Quiz nào"
            emptyDescription="Bấm Tạo Quiz mới hoặc Import đề (.xlsx) để bắt đầu."
            emptyAction={
              <div className="flex gap-2">
                <Button variant="outline" size="sm" onClick={() => setImportOpen(true)}>
                  <Upload className="h-4 w-4" aria-hidden="true" />
                  Import Excel
                </Button>
                <Button size="sm" onClick={() => setCreateOpen(true)}>
                  <ClipboardList className="h-4 w-4" aria-hidden="true" />
                  Tạo Quiz mới
                </Button>
              </div>
            }
          />
        )}

        <Dialog open={createOpen} onOpenChange={setCreateOpen}>
          <DialogContent className="max-w-md">
            <DialogHeader>
              <DialogTitle>Tạo bài Quiz mới</DialogTitle>
              <DialogDescription>
                Chọn lớp áp dụng và nhập thông tin cơ bản để mở trình soạn thảo 2 cột.
              </DialogDescription>
            </DialogHeader>
            <form onSubmit={handleCreateQuiz} className="mt-4 space-y-4">
              <div className="space-y-1.5">
                <Label>Lớp áp dụng *</Label>
                <Select value={newCourseId} onValueChange={setNewCourseId}>
                  <SelectTrigger>
                    <SelectValue placeholder="-- Chọn lớp học --" />
                  </SelectTrigger>
                  <SelectContent>
                    {courses.map((c) => (
                      <SelectItem key={c.id} value={String(c.id)}>
                        {c.courseName}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="q-create-title">Tiêu đề bài Quiz *</Label>
                <Input
                  id="q-create-title"
                  value={newTitle}
                  onChange={(e) => setNewTitle(e.target.value)}
                  placeholder="Ví dụ: Đề ôn tập giữa kỳ I"
                  required
                />
              </div>
              <div className="space-y-1.5">
                <Label>Chế độ Quiz</Label>
                <Select value={newMode} onValueChange={(v) => setNewMode(v as QuizMode)}>
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="EXAM">Kiểm tra (1 lượt · tính điểm)</SelectItem>
                    <SelectItem value="PRACTICE">Ôn tập (làm lại · kiểm tra từng câu)</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="q-create-dur">
                  {newMode === 'PRACTICE' ? 'Thời lượng (phút · tùy chọn)' : 'Thời lượng (phút) *'}
                </Label>
                <Input
                  id="q-create-dur"
                  type="number"
                  min={1}
                  max={600}
                  placeholder={newMode === 'PRACTICE' ? 'Không giới hạn' : '45'}
                  value={newDuration}
                  onChange={(e) => setNewDuration(e.target.value)}
                  required={newMode === 'EXAM'}
                />
              </div>
              <div className="flex items-center justify-between gap-3 rounded-md border border-border bg-muted/30 px-3 py-2.5">
                <div className="space-y-0.5">
                  <div className="text-sm font-medium text-foreground">
                    Xáo đề cho học viên
                  </div>
                  <div className="text-xs text-muted-foreground">
                    Đảo câu hỏi trong từng phần và đáp án A/B/C/D khi học viên làm bài; đề gốc giữ nguyên.
                  </div>
                </div>
                <Switch
                  checked={newShuffleEnabled}
                  onCheckedChange={setNewShuffleEnabled}
                />
              </div>
              <DialogFooter>
                <Button type="button" variant="outline" onClick={() => setCreateOpen(false)}>
                  Hủy
                </Button>
                <Button type="submit" disabled={creating || !newCourseId || !newTitle.trim()}>
                  Tạo &amp; Soạn câu hỏi
                </Button>
              </DialogFooter>
            </form>
          </DialogContent>
        </Dialog>

        <QuizImportWizard
          open={importOpen}
          onOpenChange={setImportOpen}
          courses={courses}
          onImported={() => {
            void qc.invalidateQueries({ queryKey: ['teacher', 'quizzes'] });
            void qc.invalidateQueries({ queryKey: ['courses'] });
          }}
        />

        <QuizResultsDialog
          open={Boolean(resultsQuizId)}
          onOpenChange={(open) => !open && setResultsQuizId(null)}
          quizId={resultsQuizId}
        />

        <ConfirmDialog
          open={Boolean(deleteTarget)}
          onOpenChange={(open) => !open && setDeleteTarget(null)}
          title="Xóa bài Quiz"
          description={
            deleteTarget
              ? `Xóa quiz "${deleteTarget.title}"? Chỉ xóa được khi chưa có học viên nào làm bài.`
              : ''
          }
          confirmLabel="Xóa Quiz"
          variant="destructive"
          loading={deleting}
          onConfirm={handleDeleteQuiz}
        />

        <Dialog open={Boolean(deadlineTarget)} onOpenChange={(open) => !open && setDeadlineTarget(null)}>
          <DialogContent className="max-w-md">
            <DialogHeader>
              <DialogTitle>Sửa hạn nộp Quiz</DialogTitle>
              <DialogDescription>
                {deadlineTarget
                  ? `Cập nhật thời gian đóng đề "${deadlineTarget.title}". Có thể gia hạn ngay cả khi đã có học viên làm bài.`
                  : ''}
              </DialogDescription>
            </DialogHeader>
            <div className="mt-4 space-y-4">
              <div className="space-y-1.5">
                <Label htmlFor="q-edit-deadline">Thời gian đóng đề mới</Label>
                <Input
                  id="q-edit-deadline"
                  type="datetime-local"
                  value={deadlineValue}
                  onChange={(e) => setDeadlineValue(e.target.value)}
                />
              </div>
              <DialogFooter className="flex-wrap gap-2">
                {deadlineTarget?.mode === 'PRACTICE' && (
                  <Button
                    type="button"
                    variant="outline"
                    disabled={savingDeadline}
                    onClick={() => void handleSaveDeadline(true)}
                  >
                    Bỏ hạn nộp
                  </Button>
                )}
                <Button
                  type="button"
                  variant="outline"
                  disabled={savingDeadline}
                  onClick={() => setDeadlineTarget(null)}
                >
                  Hủy
                </Button>
                <Button
                  type="button"
                  disabled={savingDeadline || !deadlineValue.trim()}
                  onClick={() => void handleSaveDeadline(false)}
                >
                  Lưu hạn nộp
                </Button>
              </DialogFooter>
            </div>
          </DialogContent>
        </Dialog>
      </div>
  );
}
