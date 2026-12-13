import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  CheckCircle2,
  ExternalLink,
  FilePenLine,
  Loader2,
  Maximize2,
  Send,
} from 'lucide-react';
import { useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import { assessmentsApi } from '@/api/endpoints/assessments';
import { teacherApi } from '@/api/endpoints/teacher';
import { queryKeys } from '@/api/query-keys';
import type { SubmissionDto } from '@/api/types';
import { DateText } from '@/components/shared/DateText';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog';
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
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { cn } from '@/lib/cn';

function isImageUrl(url?: string | null): boolean {
  if (!url) return false;
  return /\.(png|jpe?g|webp|gif)(\?.*)?$/i.test(url);
}

export function TeacherGradingPage() {
  const qc = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const paramAssignmentId = searchParams.get('assignmentId');

  const [assignmentId, setAssignmentId] = React.useState(paramAssignmentId || '');
  const [taskSort, setTaskSort] = React.useState('pending_desc');
  const [tab, setTab] = React.useState<'SUBMITTED' | 'GRADED'>('SUBMITTED');
  const [selectedId, setSelectedId] = React.useState<number | null>(null);
  const [score, setScore] = React.useState('');
  const [feedback, setFeedback] = React.useState('');
  const [saving, setSaving] = React.useState(false);
  const [zoomImageUrl, setZoomImageUrl] = React.useState<string | null>(null);

  const tasksQuery = useQuery({
    queryKey: queryKeys.teacherTasksSorted(taskSort),
    queryFn: () =>
      teacherApi.tasks({ sort: taskSort }).then((r) => r.data.filter((t) => t.type === 'ESSAY')),
  });

  const essayTasks = tasksQuery.data ?? [];

  React.useEffect(() => {
    if (paramAssignmentId) {
      setAssignmentId(paramAssignmentId);
    } else if (!assignmentId && essayTasks.length > 0) {
      setAssignmentId(String(essayTasks[0].id));
    }
  }, [paramAssignmentId, essayTasks, assignmentId]);

  const submissionsQuery = useQuery({
    queryKey: queryKeys.assignmentSubmissions(assignmentId || 0),
    queryFn: () => assessmentsApi.submissions(Number(assignmentId)).then((r) => r.data),
    enabled: Boolean(assignmentId),
  });

  const overview = submissionsQuery.data;
  const allSubmitted = overview?.submitted ?? [];

  const filteredList = React.useMemo(
    () => allSubmitted.filter((s) => s.status === tab),
    [allSubmitted, tab]
  );

  React.useEffect(() => {
    if (filteredList.length === 0) {
      setSelectedId(null);
      return;
    }
    if (!selectedId || !filteredList.some((s) => s.id === selectedId)) {
      setSelectedId(filteredList[0].id);
    }
  }, [filteredList, selectedId]);

  const activeSub: SubmissionDto | null =
    filteredList.find((s) => s.id === selectedId) ?? null;

  React.useEffect(() => {
    if (!activeSub) {
      setScore('');
      setFeedback('');
      return;
    }
    setScore(activeSub.score != null ? String(activeSub.score) : '');
    setFeedback(activeSub.feedback ?? '');
  }, [activeSub]);

  const maxScore = overview?.assignment.maxScore ?? 10;

  const handleSaveGrade = async (moveNext: boolean) => {
    if (!activeSub) return;
    const numericScore = Number(score);
    if (score.trim() === '' || Number.isNaN(numericScore) || numericScore < 0 || numericScore > maxScore) {
      toast.error(`Điểm phải nằm trong khoảng 0 – ${maxScore}`);
      return;
    }
    setSaving(true);
    try {
      const currentIdx = filteredList.findIndex((s) => s.id === activeSub.id);
      const nextSub = filteredList[currentIdx + 1] ?? null;

      await assessmentsApi.gradeSubmission(activeSub.id, {
        score: numericScore,
        feedback: feedback.trim() || undefined,
      });
      toast.success(`Đã lưu điểm cho ${activeSub.studentName}`);

      await qc.invalidateQueries({
        queryKey: queryKeys.assignmentSubmissions(Number(assignmentId)),
      });
      void qc.invalidateQueries({ queryKey: queryKeys.teacherTasks });
      void qc.invalidateQueries({ queryKey: queryKeys.teacherHome });

      if (moveNext && nextSub) {
        setSelectedId(nextSub.id);
      }
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể lưu điểm');
    } finally {
      setSaving(false);
    }
  };

  const selectedTask = React.useMemo(
    () => essayTasks.find((t) => String(t.id) === assignmentId) ?? null,
    [essayTasks, assignmentId]
  );

  return (
    <div className="space-y-6">
      <PageHeader
        title="Chấm bài tự luận"
        description="Xem bài nộp của học viên, nhập điểm và phản hồi liên tục trên không gian 2 cột."
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <div className="w-48">
              <Select value={taskSort} onValueChange={setTaskSort}>
                <SelectTrigger aria-label="Sắp xếp danh sách bài tập">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="pending_desc">Nhiều chờ chấm nhất</SelectItem>
                  <SelectItem value="deadline_asc">Hạn nộp gần nhất</SelectItem>
                  <SelectItem value="created_desc">Mới tạo nhất</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="w-80 sm:w-96">
              <Select
                value={assignmentId}
                onValueChange={(v) => {
                  setAssignmentId(v);
                  setSearchParams({ assignmentId: v });
                }}
              >
                <SelectTrigger
                  aria-label="Chọn bài tập"
                  title={
                    selectedTask
                      ? `${selectedTask.title} (${selectedTask.courseName})`
                      : undefined
                  }
                >
                  <SelectValue placeholder="Chọn bài tập tự luận" />
                </SelectTrigger>
                <SelectContent className="max-w-[480px]">
                  {essayTasks.map((t) => {
                    const label = `${t.title} (${t.courseName})`;
                    return (
                      <SelectItem key={t.id} value={String(t.id)} title={label}>
                        {label}
                      </SelectItem>
                    );
                  })}
                </SelectContent>
              </Select>
            </div>
          </div>
        }
      />

      {tasksQuery.isLoading ? (
        <Skeleton className="h-96 w-full" />
      ) : essayTasks.length === 0 ? (
        <EmptyState
          icon={FilePenLine}
          title="Chưa có bài tập tự luận nào"
          description="Hãy vào Lớp của tôi để giao bài tập tự luận cho học viên."
        />
      ) : submissionsQuery.isError ? (
        <ErrorState
          message={submissionsQuery.error.message}
          onRetry={() => void submissionsQuery.refetch()}
        />
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          {/* Cột trái: Danh sách bài nộp */}
          <Card className="lg:col-span-5 flex flex-col">
            <CardHeader className="pb-3">
              <div className="flex items-center justify-between gap-2">
                <CardTitle className="text-base">
                  {overview?.assignment.title ?? 'Danh sách bài nộp'}
                </CardTitle>
                <span className="text-xs text-muted-foreground tabular-nums">
                  {allSubmitted.length} đã nộp
                </span>
              </div>
              <Tabs
                value={tab}
                onValueChange={(v) => setTab(v as 'SUBMITTED' | 'GRADED')}
                className="mt-2"
              >
                <TabsList className="w-full grid grid-cols-2">
                  <TabsTrigger value="SUBMITTED">
                    Chờ chấm ({allSubmitted.filter((s) => s.status === 'SUBMITTED').length})
                  </TabsTrigger>
                  <TabsTrigger value="GRADED">
                    Đã chấm ({allSubmitted.filter((s) => s.status === 'GRADED').length})
                  </TabsTrigger>
                </TabsList>
              </Tabs>
            </CardHeader>

            <CardContent className="flex-1 p-0 border-t border-border">
              {submissionsQuery.isLoading ? (
                <div className="p-4 space-y-2">
                  <Skeleton className="h-14 w-full" />
                  <Skeleton className="h-14 w-full" />
                </div>
              ) : filteredList.length === 0 ? (
                <div className="py-12 text-center text-sm text-muted-foreground">
                  {tab === 'SUBMITTED'
                    ? 'Không còn bài nào chờ chấm!'
                    : 'Chưa có bài nào được chấm.'}
                </div>
              ) : (
                <div className="max-h-[65vh] overflow-y-auto divide-y divide-border">
                  {filteredList.map((s) => {
                    const selected = s.id === activeSub?.id;
                    return (
                      <button
                        key={s.id}
                        type="button"
                        onClick={() => setSelectedId(s.id)}
                        className={cn(
                          'flex w-full items-center justify-between gap-3 px-4 py-3 text-left transition-colors hover:bg-muted/50 cursor-pointer',
                          selected && 'bg-accent/70'
                        )}
                      >
                        <div className="min-w-0">
                          <div className="truncate text-sm font-semibold text-foreground">
                            {s.studentName}
                          </div>
                          <div className="text-xs text-muted-foreground">
                            <DateText value={s.submittedAt} mode="datetime" />
                          </div>
                        </div>
                        <div className="flex items-center gap-1.5 shrink-0">
                          <StatusBadge
                            status={s.late ? 'LATE' : 'PRESENT'}
                            label={s.late ? 'Nộp muộn' : 'Đúng hạn'}
                          />
                          {s.score != null && (
                            <span className="rounded-md bg-primary px-2 py-0.5 text-xs font-bold text-primary-foreground tabular-nums">
                              {s.score}
                            </span>
                          )}
                        </div>
                      </button>
                    );
                  })}
                </div>
              )}
            </CardContent>
          </Card>

          {/* Cột phải: Xem bài làm + Form chấm điểm */}
          <Card className="lg:col-span-7">
            <CardHeader>
              <CardTitle>
                {activeSub ? `Bài làm của ${activeSub.studentName}` : 'Chi tiết bài làm'}
              </CardTitle>
              <CardDescription>
                {activeSub
                  ? `${activeSub.studentEmail} · Thang điểm tối đa ${maxScore}`
                  : 'Chọn một học viên ở cột bên trái để bắt đầu chấm bài.'}
              </CardDescription>
            </CardHeader>

            <CardContent>
              {!activeSub ? (
                <EmptyState
                  icon={CheckCircle2}
                  title="Chưa chọn bài nộp"
                  description="Chọn một học viên từ danh sách bên trái."
                  className="py-12"
                />
              ) : (
                <div className="space-y-5">
                  {/* Xem trước tệp bài nộp */}
                  <div className="rounded-lg border border-border bg-muted/30 p-3">
                    {isImageUrl(activeSub.fileUrl) ? (
                      <div className="space-y-2">
                        <div className="flex items-center justify-between">
                          <span className="text-xs font-medium text-muted-foreground">
                            Ảnh bài làm (fitCenter)
                          </span>
                          <Button
                            type="button"
                            variant="outline"
                            size="sm"
                            onClick={() => setZoomImageUrl(activeSub.fileUrl)}
                          >
                            <Maximize2 className="h-3.5 w-3.5" aria-hidden="true" />
                            Phóng to
                          </Button>
                        </div>
                        <img
                          src={activeSub.fileUrl}
                          alt={`Bài làm của ${activeSub.studentName}`}
                          className="max-h-[340px] w-full rounded-md bg-card object-contain border border-border"
                        />
                      </div>
                    ) : (
                      <div className="flex items-center justify-between gap-3 py-2 px-1">
                        <div className="text-xs text-muted-foreground truncate">
                          Tệp bài nộp đính kèm
                        </div>
                        <a
                          href={activeSub.fileUrl}
                          target="_blank"
                          rel="noreferrer"
                          className="inline-flex items-center gap-1.5 rounded-md border border-border bg-card px-3 py-1.5 text-xs font-semibold text-primary hover:bg-accent"
                        >
                          Mở tệp bài làm
                          <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
                        </a>
                      </div>
                    )}
                  </div>

                  {/* Form nhập điểm & nhận xét */}
                  <div className="space-y-4">
                    <div className="space-y-1.5 max-w-[200px]">
                      <Label htmlFor="grade-score">Điểm (0 – {maxScore}) *</Label>
                      <Input
                        id="grade-score"
                        type="number"
                        min={0}
                        max={maxScore}
                        step="0.25"
                        value={score}
                        onChange={(e) => setScore(e.target.value)}
                        placeholder={`0 – ${maxScore}`}
                        className="tabular-nums font-semibold"
                      />
                    </div>

                    <div className="space-y-1.5">
                      <Label htmlFor="grade-feedback">Nhận xét cho học viên</Label>
                      <Textarea
                        id="grade-feedback"
                        rows={4}
                        value={feedback}
                        onChange={(e) => setFeedback(e.target.value)}
                        placeholder="Ghi nhận điểm mạnh, lỗi cần khắc phục..."
                      />
                    </div>

                    <div className="flex flex-wrap justify-end gap-2 pt-2">
                      <Button
                        type="button"
                        variant="outline"
                        disabled={saving}
                        onClick={() => void handleSaveGrade(false)}
                      >
                        Lưu điểm
                      </Button>
                      <Button
                        type="button"
                        disabled={saving}
                        onClick={() => void handleSaveGrade(true)}
                      >
                        {saving ? (
                          <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                        ) : (
                          <Send className="h-4 w-4" aria-hidden="true" />
                        )}
                        Lưu &amp; Chuyển bài kế tiếp
                      </Button>
                    </div>
                  </div>
                </div>
              )}
            </CardContent>
          </Card>
        </div>
      )}

      <Dialog open={Boolean(zoomImageUrl)} onOpenChange={(open) => !open && setZoomImageUrl(null)}>
        <DialogContent className="max-w-4xl">
          <DialogHeader>
            <DialogTitle>Xem phóng to bài làm</DialogTitle>
          </DialogHeader>
          {zoomImageUrl && (
            <img
              src={zoomImageUrl}
              alt="Bài làm phóng to"
              className="max-h-[78vh] w-full object-contain rounded-md"
            />
          )}
        </DialogContent>
      </Dialog>
    </div>
  );
}
