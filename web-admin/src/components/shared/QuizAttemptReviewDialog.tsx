import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  BookOpen,
  CheckCircle2,
  ClipboardCheck,
  ExternalLink,
  HelpCircle,
  Loader2,
  XCircle,
} from 'lucide-react';
import { assessmentsApi } from '@/api/endpoints/assessments';
import { knowledgeApi } from '@/api/endpoints/knowledge';
import { queryKeys } from '@/api/query-keys';
import { DateText } from '@/components/shared/DateText';
import { DifficultyStatsPanel } from '@/components/shared/DifficultyStatsPanel';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { MathText } from '@/components/shared/MathText';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Skeleton } from '@/components/ui/skeleton';
import { cn } from '@/lib/cn';

interface QuizAttemptReviewDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  attemptId: number | null;
  studentName?: string;
  studentEmail?: string;
}

type ReviewFilter = 'ALL' | 'WRONG' | 'CORRECT';

function QuestionKnowledgeBlock({
  questionId,
  courseId,
  topicId,
  topicPath,
  knowledgeNote,
}: {
  questionId: number;
  courseId?: number | null;
  topicId?: number | null;
  topicPath?: string | null;
  knowledgeNote?: string | null;
}) {
  const [expanded, setExpanded] = React.useState(false);

  const resolveQuery = useQuery({
    queryKey: queryKeys.knowledgeResolve(questionId, courseId ?? 0),
    queryFn: () => knowledgeApi.resolve(questionId, courseId!).then((r) => r.data),
    enabled: expanded && Boolean(courseId) && Boolean(topicId),
  });

  if (!knowledgeNote && !topicId) return null;

  return (
    <div className="rounded-md border border-border bg-accent/30 px-3 py-2.5 text-xs space-y-2">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="inline-flex items-center gap-1.5 font-semibold text-foreground">
          <BookOpen className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
          <span>Kiến thức liên quan</span>
          {topicPath && (
            <span className="font-normal text-muted-foreground">· {topicPath}</span>
          )}
        </div>
        {courseId != null && topicId != null && (
          <Button
            type="button"
            variant="outline"
            size="sm"
            className="h-6 px-2 text-[11px]"
            onClick={() => setExpanded((v) => !v)}
          >
            {expanded ? 'Thu gọn tài liệu' : 'Xem tài liệu lớp'}
          </Button>
        )}
      </div>

      {knowledgeNote && (
        <MathText text={knowledgeNote} className="text-xs text-foreground" />
      )}

      {expanded && (
        <div className="border-t border-border pt-2 space-y-1.5">
          {resolveQuery.isLoading ? (
            <div className="inline-flex items-center gap-1.5 text-muted-foreground">
              <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
              Đang tìm tài liệu của lớp...
            </div>
          ) : resolveQuery.isError ? (
            <div className="text-destructive">{resolveQuery.error.message}</div>
          ) : resolveQuery.data ? (
            resolveQuery.data.materials.length === 0 ? (
              <div className="text-muted-foreground">
                {resolveQuery.data.emptyReason ?? 'Lớp chưa có tài liệu cho bài này'}
              </div>
            ) : (
              <div className="space-y-1.5">
                {resolveQuery.data.fallbackToChapter && (
                  <div className="text-[11px] font-medium text-[#B54708]">
                    Hiển thị tài liệu cấp Chương cha (bài chưa có tài liệu riêng):
                  </div>
                )}
                {resolveQuery.data.materials.map((m) => (
                  <div
                    key={m.id}
                    className="flex flex-wrap items-center justify-between gap-2 rounded border border-border bg-card px-2.5 py-1.5"
                  >
                    <div className="min-w-0">
                      <div className="font-medium text-foreground truncate">{m.title}</div>
                      {m.pageHint && (
                        <div className="text-[11px] text-muted-foreground">{m.pageHint}</div>
                      )}
                    </div>
                    <a
                      href={m.fileUrl}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex items-center gap-1 text-[11px] font-medium text-primary hover:underline shrink-0"
                    >
                      Mở tài liệu
                      <ExternalLink className="h-3 w-3" aria-hidden="true" />
                    </a>
                  </div>
                ))}
              </div>
            )
          ) : null}
        </div>
      )}
    </div>
  );
}

export function QuizAttemptReviewDialog({
  open,
  onOpenChange,
  attemptId,
  studentName,
  studentEmail,
}: QuizAttemptReviewDialogProps) {
  const [filter, setFilter] = React.useState<ReviewFilter>('ALL');

  React.useEffect(() => {
    if (open) setFilter('ALL');
  }, [open, attemptId]);

  const query = useQuery({
    queryKey: queryKeys.quizAttemptReview(attemptId ?? 0),
    queryFn: () => assessmentsApi.reviewQuizAttempt(attemptId!).then((r) => r.data),
    enabled: open && Boolean(attemptId),
  });

  const data = query.data;
  const filteredQuestions = React.useMemo(() => {
    const qs = data?.questions ?? [];
    if (filter === 'ALL') return qs;
    if (filter === 'CORRECT') return qs.filter((q) => q.correct === true);
    return qs.filter((q) => q.correct !== true);
  }, [data?.questions, filter]);

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-4xl max-h-[88vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <ClipboardCheck className="h-4 w-4 text-primary" aria-hidden="true" />
            {studentName ? `Bài làm: ${studentName}` : 'Chi tiết bài làm Quiz'}
          </DialogTitle>
          <DialogDescription>
            {data
              ? `${data.title}${studentEmail ? ` · ${studentEmail}` : ''}`
              : 'Xem chi tiết từng câu trả lời của học viên, đáp án đúng và lời giải.'}
          </DialogDescription>
        </DialogHeader>

        {query.isLoading ? (
          <div className="mt-4 space-y-3">
            <Skeleton className="h-20 w-full" />
            <Skeleton className="h-40 w-full" />
            <Skeleton className="h-40 w-full" />
          </div>
        ) : query.isError ? (
          <ErrorState message={query.error.message} onRetry={() => void query.refetch()} />
        ) : !data ? (
          <EmptyState title="Không có dữ liệu bài làm" className="mt-4 py-8" />
        ) : (
          <div className="mt-4 space-y-4">
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
              <div className="rounded-lg border border-border bg-muted/40 p-3 text-center">
                <div className="font-heading text-xl font-bold tabular-nums text-primary">
                  {data.summary.score}
                </div>
                <div className="mt-0.5 text-xs text-muted-foreground">Điểm số</div>
              </div>
              <div className="rounded-lg border border-border bg-muted/40 p-3 text-center">
                <div className="font-heading text-xl font-bold tabular-nums text-foreground">
                  {data.summary.correctCount}/{data.summary.totalQuestions}
                </div>
                <div className="mt-0.5 text-xs text-muted-foreground">Số câu đúng</div>
              </div>
              <div className="rounded-lg border border-border bg-muted/40 p-3 text-center">
                <div className="font-heading text-xl font-bold tabular-nums text-foreground">
                  {data.exitCount}/2
                </div>
                <div className="mt-0.5 text-xs text-muted-foreground">
                  {data.summary.autoSubmitted ? 'Tự động nộp' : 'Số lần thoát'}
                </div>
              </div>
              <div className="rounded-lg border border-border bg-muted/40 p-3 text-center">
                <div className="text-sm font-semibold text-foreground tabular-nums">
                  <DateText value={data.summary.submittedAt} mode="datetime" />
                </div>
                <div className="mt-0.5 text-xs text-muted-foreground">Thời điểm nộp</div>
              </div>
            </div>

            <DifficultyStatsPanel stats={data.difficultyStats} compact />

            <div className="flex flex-wrap items-center gap-2">
              {(
                [
                  ['ALL', `Tất cả (${data.questions.length})`],
                  ['WRONG', `Câu sai / Bỏ trống (${data.questions.filter((q) => q.correct !== true).length})`],
                  ['CORRECT', `Câu đúng (${data.questions.filter((q) => q.correct === true).length})`],
                ] as const
              ).map(([key, label]) => (
                <Button
                  key={key}
                  type="button"
                  size="sm"
                  variant={filter === key ? 'default' : 'outline'}
                  onClick={() => setFilter(key)}
                >
                  {label}
                </Button>
              ))}
            </div>

            {filteredQuestions.length === 0 ? (
              <EmptyState
                title="Không có câu hỏi nào khớp bộ lọc"
                description="Chọn bộ lọc khác để xem các câu hỏi trong bài làm."
                className="py-8"
              />
            ) : (
              <div className="space-y-4">
                {filteredQuestions.map((q, idx) => {
                  const displayIdx = q.orderIndex > 0 ? q.orderIndex : idx + 1;
                  return (
                    <div
                      key={q.id}
                      className="rounded-lg border border-border bg-card p-4 space-y-3"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-heading text-sm font-bold tabular-nums text-primary">
                            Câu {displayIdx}
                          </span>
                          <StatusBadge status={q.type ?? 'MCQ'} />
                          {q.difficulty && <StatusBadge status={q.difficulty} />}
                          {q.topicPath && (
                            <span className="rounded bg-muted px-2 py-0.5 text-[11px] text-muted-foreground">
                              {q.topicPath}
                            </span>
                          )}
                        </div>

                        <div className="flex items-center gap-2">
                          {q.earnedPoints != null && (
                            <span className="text-xs font-medium text-muted-foreground tabular-nums">
                              +{q.earnedPoints}
                              {q.points != null ? `/${q.points}` : ''}đ
                            </span>
                          )}
                          {q.correct === null ? (
                            <StatusBadge status="NEUTRAL" label="Bỏ trống" tone="neutral" />
                          ) : q.correct ? (
                            <StatusBadge status="GRADED" label="Đúng" tone="success" />
                          ) : (
                            <StatusBadge status="REJECTED" label="Sai" tone="danger" />
                          )}
                        </div>
                      </div>

                      <MathText text={q.content} />

                      {q.imageUrl && (
                        <img
                          src={q.imageUrl}
                          alt={`Ảnh câu ${displayIdx}`}
                          className="max-h-[260px] w-full rounded-md border border-border bg-background object-contain p-1"
                        />
                      )}

                      {q.type === 'MCQ' && (
                        <div className="space-y-1.5">
                          {q.options.map((o, oIdx) => {
                            const selected = q.selectedOptionId === o.id;
                            const isCorrectOpt = o.correct;
                            return (
                              <div
                                key={o.id}
                                className={cn(
                                  'rounded-md border px-3 py-2 text-xs space-y-1.5',
                                  isCorrectOpt
                                    ? 'border-[#ABEFC6] bg-[#ECFDF3]/70'
                                    : selected
                                      ? 'border-[#FECDCA] bg-[#FEF3F2]/70'
                                      : 'border-border bg-background'
                                )}
                              >
                                <div className="flex items-start justify-between gap-2">
                                  <div className="flex items-start gap-2 min-w-0 flex-1">
                                    <span className="font-bold">
                                      {o.label || String.fromCharCode(65 + oIdx)}.
                                    </span>
                                    <MathText text={o.content} className="text-xs flex-1" />
                                  </div>
                                  <div className="flex items-center gap-1.5 shrink-0">
                                    {selected && (
                                      <span
                                        className={cn(
                                          'inline-flex items-center gap-1 font-semibold',
                                          isCorrectOpt ? 'text-[#067647]' : 'text-[#B42318]'
                                        )}
                                      >
                                        {isCorrectOpt ? (
                                          <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
                                        ) : (
                                          <XCircle className="h-3.5 w-3.5" aria-hidden="true" />
                                        )}
                                        HV chọn
                                      </span>
                                    )}
                                    {!selected && isCorrectOpt && (
                                      <span className="inline-flex items-center gap-1 font-semibold text-[#067647]">
                                        <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
                                        Đáp án đúng
                                      </span>
                                    )}
                                  </div>
                                </div>
                                {o.imageUrl && (
                                  <img
                                    src={o.imageUrl}
                                    alt={`Ảnh đáp án ${o.label || oIdx + 1}`}
                                    className="max-h-[160px] w-full rounded bg-white object-contain p-1"
                                  />
                                )}
                              </div>
                            );
                          })}
                        </div>
                      )}

                      {q.type === 'TRUE_FALSE' && (
                        <div className="space-y-1.5">
                          {q.options.map((o, oIdx) => {
                            const rawChoice = q.tfChoices?.[String(o.id)];
                            const hasChoice = typeof rawChoice === 'boolean';
                            const match = hasChoice && rawChoice === o.correct;
                            return (
                              <div
                                key={o.id}
                                className={cn(
                                  'rounded-md border px-3 py-2 text-xs space-y-1.5',
                                  !hasChoice
                                    ? 'border-border bg-background'
                                    : match
                                      ? 'border-[#ABEFC6] bg-[#ECFDF3]/60'
                                      : 'border-[#FECDCA] bg-[#FEF3F2]/60'
                                )}
                              >
                                <div className="flex flex-wrap items-start justify-between gap-2">
                                  <div className="flex items-start gap-1.5 min-w-0 flex-1">
                                    <span className="font-bold lowercase">
                                      {o.label || String.fromCharCode(97 + oIdx)})
                                    </span>
                                    <MathText text={o.content} className="text-xs flex-1" />
                                  </div>
                                  <div className="flex items-center gap-2 shrink-0 text-[11px]">
                                    <span className="text-muted-foreground">
                                      HV:{' '}
                                      <strong
                                        className={cn(
                                          !hasChoice
                                            ? 'text-muted-foreground'
                                            : match
                                              ? 'text-[#067647]'
                                              : 'text-[#B42318]'
                                        )}
                                      >
                                        {hasChoice ? (rawChoice ? 'Đúng' : 'Sai') : 'Bỏ trống'}
                                      </strong>
                                    </span>
                                    <span className="text-muted-foreground">
                                      · Đáp án:{' '}
                                      <strong className="text-foreground">
                                        {o.correct ? 'Đúng' : 'Sai'}
                                      </strong>
                                    </span>
                                  </div>
                                </div>
                                {o.imageUrl && (
                                  <img
                                    src={o.imageUrl}
                                    alt={`Ảnh ý ${o.label || oIdx + 1}`}
                                    className="max-h-[160px] w-full rounded bg-white object-contain p-1"
                                  />
                                )}
                              </div>
                            );
                          })}
                        </div>
                      )}

                      {q.type === 'SHORT_ANSWER' && (
                        <div className="grid grid-cols-1 gap-2 sm:grid-cols-2 text-xs">
                          <div
                            className={cn(
                              'rounded-md border px-3 py-2',
                              q.correct === true
                                ? 'border-[#ABEFC6] bg-[#ECFDF3]/60'
                                : q.answerText
                                  ? 'border-[#FECDCA] bg-[#FEF3F2]/60'
                                  : 'border-border bg-muted/30'
                            )}
                          >
                            <div className="text-muted-foreground">Học viên trả lời</div>
                            <div className="mt-0.5 font-semibold text-foreground">
                              {q.answerText?.trim() ? q.answerText : 'Bỏ trống'}
                            </div>
                          </div>
                          <div className="rounded-md border border-[#ABEFC6] bg-[#ECFDF3]/60 px-3 py-2">
                            <div className="text-muted-foreground">Đáp án đúng</div>
                            <div className="mt-0.5 font-semibold text-[#067647]">
                              {q.correctAnswer || '—'}
                            </div>
                          </div>
                        </div>
                      )}

                      {q.explanation && (
                        <div className="rounded-md border border-border bg-muted/30 px-3 py-2 text-xs space-y-1">
                          <div className="inline-flex items-center gap-1 font-semibold text-foreground">
                            <HelpCircle className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
                            Lời giải
                          </div>
                          <MathText text={q.explanation} className="text-xs text-muted-foreground" />
                        </div>
                      )}

                      <QuestionKnowledgeBlock
                        questionId={q.id}
                        courseId={data.courseId}
                        topicId={q.topicId}
                        topicPath={q.topicPath}
                        knowledgeNote={q.knowledgeNote}
                      />
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        )}
      </DialogContent>
    </Dialog>
  );
}
