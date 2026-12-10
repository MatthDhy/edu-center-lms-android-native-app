import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Bar, BarChart, CartesianGrid, XAxis, YAxis } from 'recharts';
import { toast } from 'sonner';
import { assessmentsApi } from '@/api/endpoints/assessments';
import { queryKeys } from '@/api/query-keys';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { DateText } from '@/components/shared/DateText';
import { DifficultyStatsPanel } from '@/components/shared/DifficultyStatsPanel';
import { ErrorState } from '@/components/shared/ErrorState';
import { MathText } from '@/components/shared/MathText';
import { QuizAttemptReviewDialog } from '@/components/shared/QuizAttemptReviewDialog';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import {
  ChartContainer,
  ChartTooltip,
  ChartTooltipContent,
  type ChartConfig,
} from '@/components/ui/chart';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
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

const chartConfig: ChartConfig = {
  count: { label: 'Số học viên', color: '#0F5F57' },
};

interface QuizResultsDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  quizId: number | null;
}

export function QuizResultsDialog({ open, onOpenChange, quizId }: QuizResultsDialogProps) {
  const qc = useQueryClient();
  const [tab, setTab] = React.useState('students');
  const [releaseOpen, setReleaseOpen] = React.useState(false);
  const [releasing, setReleasing] = React.useState(false);
  const [reviewStudent, setReviewStudent] = React.useState<{
    attemptId: number;
    fullName: string;
    email: string;
  } | null>(null);

  React.useEffect(() => {
    if (open) {
      setTab('students');
      setReviewStudent(null);
    }
  }, [open, quizId]);

  const query = useQuery({
    queryKey: queryKeys.quizResults(quizId ?? 0),
    queryFn: () => assessmentsApi.quizResults(quizId!).then((r) => r.data),
    enabled: open && Boolean(quizId),
  });

  const data = query.data;
  const isPractice = data?.quiz.mode === 'PRACTICE';
  const canReleaseManual =
    Boolean(data) &&
    data?.quiz.mode !== 'PRACTICE' &&
    data?.quiz.revealPolicy === 'MANUAL' &&
    !data?.quiz.answersReleased;

  const handleReleaseAnswers = async () => {
    if (!quizId) return;
    setReleasing(true);
    try {
      await assessmentsApi.releaseQuizAnswers(quizId);
      toast.success('Đã công bố đáp án cho học viên');
      setReleaseOpen(false);
      await qc.invalidateQueries({ queryKey: queryKeys.quizResults(quizId) });
      void qc.invalidateQueries({ queryKey: queryKeys.quizPreview(quizId) });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể công bố đáp án');
    } finally {
      setReleasing(false);
    }
  };

  const histogramData = React.useMemo(
    () =>
      (data?.histogram ?? []).map((v, i) => ({
        range: i === 9 ? '9–10' : `${i}–${i + 1}`,
        count: v,
      })),
    [data?.histogram]
  );

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-4xl max-h-[88vh] overflow-y-auto">
        <DialogHeader>
          <div className="flex flex-wrap items-center justify-between gap-2 pr-6">
            <div className="flex flex-wrap items-center gap-2">
              <DialogTitle>
                {data ? `Kết quả & Phổ điểm: ${data.quiz.title}` : 'Kết quả Quiz'}
              </DialogTitle>
              {data?.quiz.mode && <StatusBadge status={data.quiz.mode} />}
              {data?.quiz.revealPolicy === 'MANUAL' && (
                <StatusBadge
                  status={data.quiz.answersReleased ? 'PUBLISHED' : 'DRAFT'}
                  label={data.quiz.answersReleased ? 'Đã công bố đáp án' : 'Chưa công bố đáp án'}
                />
              )}
            </div>
            {canReleaseManual && (
              <Button size="sm" onClick={() => setReleaseOpen(true)}>
                Công bố đáp án
              </Button>
            )}
          </div>
          <DialogDescription>
            Thống kê điểm học viên và tỷ lệ đúng theo từng dạng câu hỏi THPT (Phần I, II, III).
          </DialogDescription>
        </DialogHeader>

        {query.isLoading ? (
          <div className="mt-4 space-y-3">
            <Skeleton className="h-20 w-full" />
            <Skeleton className="h-44 w-full" />
          </div>
        ) : query.isError ? (
          <ErrorState message={query.error.message} onRetry={() => void query.refetch()} />
        ) : data ? (
          <div className="mt-4 space-y-5">
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
              {[
                ['Đã nộp', `${data.submittedCount}/${data.totalStudents}`],
                ['Đang làm', String(data.inProgressCount)],
                ['Điểm trung bình', data.avgScore != null ? String(data.avgScore) : '—'],
                ['Cao / Thấp nhất', `${data.maxScore ?? '—'} / ${data.minScore ?? '—'}`],
              ].map(([k, v]) => (
                <div key={k} className="rounded-lg border border-border bg-muted/40 p-3 text-center">
                  <div className="font-heading text-xl font-bold tabular-nums text-primary">{v}</div>
                  <div className="text-xs text-muted-foreground mt-0.5">{k}</div>
                </div>
              ))}
            </div>

            <div className="rounded-lg border border-border p-4">
              <div className="mb-2 text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                Phổ điểm
              </div>
              <ChartContainer config={chartConfig} className="h-[180px]">
                <BarChart data={histogramData}>
                  <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#E7E5E4" />
                  <XAxis dataKey="range" tickLine={false} axisLine={false} tick={{ fontSize: 11 }} />
                  <YAxis
                    allowDecimals={false}
                    tickLine={false}
                    axisLine={false}
                    width={32}
                    tick={{ fontSize: 11 }}
                  />
                  <ChartTooltip content={<ChartTooltipContent />} />
                  <Bar dataKey="count" fill="#0F5F57" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ChartContainer>
            </div>

            <DifficultyStatsPanel stats={data.difficultyStats} />

            <Tabs value={tab} onValueChange={setTab}>
              <TabsList>
                <TabsTrigger value="students">Học viên ({data.students.length})</TabsTrigger>
                <TabsTrigger value="questions">
                  Phân tích câu hỏi ({data.questionStats.length})
                </TabsTrigger>
              </TabsList>

              <TabsContent value="students">
                <div className="rounded-lg border border-border overflow-hidden">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>Học viên</TableHead>
                        <TableHead>Trạng thái</TableHead>
                        <TableHead>Điểm</TableHead>
                        {isPractice && <TableHead>Số lượt · Cao nhất</TableHead>}
                        <TableHead>Thoát app</TableHead>
                        <TableHead>Nộp lúc</TableHead>
                        <TableHead className="text-right">Bài làm</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {data.students.map((s) => (
                        <TableRow key={s.studentId}>
                          <TableCell>
                            <div className="font-medium">{s.fullName}</div>
                            <div className="text-xs text-muted-foreground">{s.email}</div>
                          </TableCell>
                          <TableCell>
                            <StatusBadge status={s.status} />
                          </TableCell>
                          <TableCell className="font-bold tabular-nums">
                            {s.score ?? '—'}
                          </TableCell>
                          {isPractice && (
                            <TableCell className="text-xs tabular-nums">
                              {(s.attemptCount ?? 0) > 0
                                ? `${s.attemptCount} lượt · ${s.bestScore ?? '—'}`
                                : '—'}
                            </TableCell>
                          )}
                          <TableCell className="text-xs tabular-nums">
                            {s.status === 'NOT_STARTED' ? (
                              '—'
                            ) : (
                              <span
                                className={
                                  s.autoSubmitted ? 'font-semibold text-destructive' : undefined
                                }
                              >
                                {s.exitCount}/2{s.autoSubmitted ? ' · tự nộp' : ''}
                              </span>
                            )}
                          </TableCell>
                          <TableCell className="text-xs text-muted-foreground">
                            <DateText value={s.submittedAt} mode="datetime" />
                          </TableCell>
                          <TableCell className="text-right">
                            {s.status === 'SUBMITTED' && s.attemptId != null ? (
                              <Button
                                type="button"
                                size="sm"
                                variant="outline"
                                onClick={() =>
                                  setReviewStudent({
                                    attemptId: s.attemptId!,
                                    fullName: s.fullName,
                                    email: s.email,
                                  })
                                }
                              >
                                Xem bài làm
                              </Button>
                            ) : (
                              <span className="text-xs text-muted-foreground">—</span>
                            )}
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </div>
              </TabsContent>

              <TabsContent value="questions" className="space-y-3">
                {data.questionStats.map((q) => (
                  <div
                    key={q.questionId}
                    className="rounded-lg border border-border bg-card p-4 space-y-2.5"
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex items-center gap-2">
                        <span className="font-heading text-sm font-bold tabular-nums">
                          Câu {q.orderIndex}
                        </span>
                        <StatusBadge status={q.type} />
                      </div>
                      <div className="text-xs font-semibold tabular-nums">
                        {q.correctCount}/{q.answeredCount} đúng (
                        {q.correctRate != null ? `${q.correctRate}%` : '—'})
                      </div>
                    </div>

                    <MathText text={q.content} className="text-xs text-muted-foreground" />

                    {q.type === 'TRUE_FALSE' && q.optionStats && q.optionStats.length > 0 && (
                      <div className="grid grid-cols-1 gap-2 pt-1 sm:grid-cols-2">
                        {q.optionStats.map((opt) => (
                          <div
                            key={opt.optionId}
                            className="flex items-center justify-between gap-2 rounded-md border border-border bg-muted/30 px-3 py-1.5 text-xs"
                          >
                            <span className="font-semibold uppercase">Ý {opt.label})</span>
                            <span className="tabular-nums">
                              {opt.correctCount}/{opt.answeredCount} đúng (
                              {opt.correctRate != null ? `${opt.correctRate}%` : '—'})
                            </span>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                ))}
              </TabsContent>
            </Tabs>
          </div>
        ) : null}
      </DialogContent>

      <QuizAttemptReviewDialog
        open={Boolean(reviewStudent)}
        onOpenChange={(nextOpen) => {
          if (!nextOpen) setReviewStudent(null);
        }}
        attemptId={reviewStudent?.attemptId ?? null}
        studentName={reviewStudent?.fullName}
        studentEmail={reviewStudent?.email}
      />

      <ConfirmDialog
        open={releaseOpen}
        onOpenChange={setReleaseOpen}
        title="Công bố đáp án cho học viên"
        description="Sau khi công bố, mọi học viên đã nộp bài có thể xem đáp án đúng và lời giải chi tiết. Hành động này không thể thu hồi."
        confirmLabel="Công bố đáp án"
        loading={releasing}
        onConfirm={handleReleaseAnswers}
      />
    </Dialog>
  );
}
