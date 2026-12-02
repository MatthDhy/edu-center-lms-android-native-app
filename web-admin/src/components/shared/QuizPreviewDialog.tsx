import { useQuery } from '@tanstack/react-query';
import { BookOpen } from 'lucide-react';
import { assessmentsApi } from '@/api/endpoints/assessments';
import { queryKeys } from '@/api/query-keys';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { MathText } from '@/components/shared/MathText';
import { StatusBadge } from '@/components/shared/StatusBadge';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Skeleton } from '@/components/ui/skeleton';
import { cn } from '@/lib/cn';

interface QuizPreviewDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  quizId: number | null;
}

export function QuizPreviewDialog({ open, onOpenChange, quizId }: QuizPreviewDialogProps) {
  const query = useQuery({
    queryKey: queryKeys.quizPreview(quizId ?? 0),
    queryFn: () => assessmentsApi.previewQuiz(quizId!).then((r) => r.data),
    enabled: open && Boolean(quizId),
  });

  const data = query.data;

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-3xl max-h-[88vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <BookOpen className="h-4 w-4 text-primary" aria-hidden="true" />
            {data ? data.quiz.title : 'Xem trước đề Quiz'}
          </DialogTitle>
          <DialogDescription>
            {data
              ? `${data.questions.length} câu hỏi · ${data.quiz.durationMinutes} phút${
                  data.quiz.gradeLevel ? ` · Khối ${data.quiz.gradeLevel}` : ''
                }${data.quiz.subject ? ` · ${data.quiz.subject}` : ''}`
              : 'Hiển thị đầy đủ công thức KaTeX, ảnh đính kèm và đáp án đúng.'}
          </DialogDescription>
        </DialogHeader>

        {query.isLoading ? (
          <div className="mt-4 space-y-3">
            <Skeleton className="h-24 w-full" />
            <Skeleton className="h-24 w-full" />
          </div>
        ) : query.isError ? (
          <ErrorState message={query.error.message} onRetry={() => void query.refetch()} />
        ) : !data || data.questions.length === 0 ? (
          <EmptyState title="Đề mẫu chưa có câu hỏi nào" className="mt-4 py-8" />
        ) : (
          <div className="mt-4 space-y-4">
            {data.questions.map((q, idx) => (
              <div
                key={q.id}
                className="rounded-lg border border-border bg-background/50 p-4 space-y-3"
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="font-heading text-xs font-bold uppercase text-primary">
                    Câu {idx + 1}
                  </span>
                  <StatusBadge status={q.type ?? 'MCQ'} />
                </div>

                <MathText text={q.content} />

                {q.imageUrl && (
                  <img
                    src={q.imageUrl}
                    alt={`Ảnh câu ${idx + 1}`}
                    className="max-h-[260px] w-full rounded-md border border-border bg-card object-contain p-1"
                  />
                )}

                {q.type === 'MCQ' && (
                  <div className="space-y-1.5">
                    {q.options.map((o, oIdx) => (
                      <div
                        key={o.id}
                        className={cn(
                          'rounded-md border px-3 py-2 text-xs space-y-1.5',
                          o.correct ? 'border-primary bg-accent/50' : 'border-border bg-card'
                        )}
                      >
                        <div className="flex items-start gap-2">
                          <span className="font-bold">
                            {o.label || String.fromCharCode(65 + oIdx)}.
                          </span>
                          <MathText text={o.content} className="text-xs flex-1" />
                        </div>
                        {o.imageUrl && (
                          <img
                            src={o.imageUrl}
                            alt={`Ảnh đáp án ${oIdx + 1}`}
                            className="max-h-[160px] w-full rounded bg-white object-contain p-1"
                          />
                        )}
                      </div>
                    ))}
                  </div>
                )}

                {q.type === 'TRUE_FALSE' && (
                  <div className="space-y-1.5">
                    {q.options.map((o, oIdx) => (
                      <div
                        key={o.id}
                        className="flex items-start justify-between gap-2 rounded-md border border-border bg-card px-3 py-2 text-xs"
                      >
                        <div className="flex items-start gap-1.5 min-w-0 flex-1">
                          <span className="font-bold uppercase">
                            {o.label || String.fromCharCode(97 + oIdx)})
                          </span>
                          <MathText text={o.content} className="text-xs" />
                        </div>
                        <StatusBadge
                          status={o.correct ? 'ACTIVE' : 'LOCKED'}
                          label={o.correct ? 'Đúng' : 'Sai'}
                        />
                      </div>
                    ))}
                  </div>
                )}

                {q.type === 'SHORT_ANSWER' && (
                  <div className="rounded-md border border-border bg-card px-3 py-2 text-xs">
                    <span className="text-muted-foreground">Đáp án chấp nhận: </span>
                    <code className="font-mono font-semibold text-primary">
                      {q.correctAnswer || '—'}
                    </code>
                  </div>
                )}

                {q.explanation && (
                  <div className="rounded-md bg-muted/50 px-3 py-2 text-xs">
                    <div className="mb-1 font-semibold text-muted-foreground">Lời giải:</div>
                    <MathText text={q.explanation} className="text-xs" />
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </DialogContent>
    </Dialog>
  );
}
