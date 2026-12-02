import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AlertCircle,
  AlertTriangle,
  ArrowDown,
  ArrowLeft,
  ArrowUp,
  BarChart3,
  BookmarkPlus,
  ImagePlus,
  Loader2,
  Monitor,
  Plus,
  Save,
  Send,
  Smartphone,
  Trash2,
  X,
} from 'lucide-react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import { assessmentsApi } from '@/api/endpoints/assessments';
import { queryKeys } from '@/api/query-keys';
import type {
  QuestionType,
  QuizOptionInput,
  QuizQuestionDto,
  QuizQuestionInput,
  ScoringConfigDto,
} from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { ErrorState } from '@/components/shared/ErrorState';
import { MathText } from '@/components/shared/MathText';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader } from '@/components/ui/card';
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
import { Skeleton } from '@/components/ui/skeleton';
import { Switch } from '@/components/ui/switch';
import { Textarea } from '@/components/ui/textarea';
import { cn } from '@/lib/cn';
import { toInputDateTime } from '@/lib/format';
import { QuizResultsDialog } from '../components/QuizResultsDialog';

const DEFAULT_SCORING: ScoringConfigDto = {
  mcqPoints: 0.25,
  trueFalsePoints: 1.0,
  shortAnswerPoints: 0.5,
  tfPartial: [0.1, 0.25, 0.5, 1.0],
  normalizeToTen: true,
};

function dtoToQuestionInput(q: QuizQuestionDto): QuizQuestionInput {
  return {
    type: q.type ?? 'MCQ',
    points: q.points ?? undefined,
    content: q.content,
    explanation: q.explanation ?? '',
    imageUrl: q.imageUrl ?? null,
    imageWidth: q.imageWidth ?? null,
    imageHeight: q.imageHeight ?? null,
    pendingImage: q.pendingImage ?? null,
    correctAnswer: q.correctAnswer ?? '',
    options: (q.options ?? []).map((o) => ({
      label: o.label ?? undefined,
      content: o.content,
      correct: o.correct,
      imageUrl: o.imageUrl ?? null,
      imageWidth: o.imageWidth ?? null,
      imageHeight: o.imageHeight ?? null,
      pendingImage: o.pendingImage ?? null,
    })),
  };
}

function createEmptyQuestion(type: QuestionType): QuizQuestionInput {
  if (type === 'TRUE_FALSE') {
    return {
      type: 'TRUE_FALSE',
      content: '',
      explanation: '',
      options: ['a', 'b', 'c', 'd'].map((label) => ({
        label,
        content: '',
        correct: false,
      })),
    };
  }
  if (type === 'SHORT_ANSWER') {
    return {
      type: 'SHORT_ANSWER',
      content: '',
      explanation: '',
      correctAnswer: '',
      options: [],
    };
  }
  return {
    type: 'MCQ',
    content: '',
    explanation: '',
    options: ['A', 'B', 'C', 'D'].map((label, idx) => ({
      label,
      content: '',
      correct: idx === 0,
    })),
  };
}

export function QuizBuilderPage() {
  const { id } = useParams();
  const quizId = Number(id);
  const navigate = useNavigate();
  const location = useLocation();
  const qc = useQueryClient();

  const initialWarnings =
    ((location.state as { importWarnings?: string[] } | null)?.importWarnings ?? []);
  const [importWarnings, setImportWarnings] = React.useState<string[]>(initialWarnings);

  const detailQuery = useQuery({
    queryKey: queryKeys.quizPreview(quizId),
    queryFn: () => assessmentsApi.previewQuiz(quizId).then((r) => r.data),
    enabled: Number.isFinite(quizId) && quizId > 0,
  });

  // Metadata state
  const [title, setTitle] = React.useState('');
  const [description, setDescription] = React.useState('');
  const [durationMinutes, setDurationMinutes] = React.useState('45');
  const [startTime, setStartTime] = React.useState('');
  const [endTime, setEndTime] = React.useState('');
  const [scoring, setScoring] = React.useState<ScoringConfigDto>(DEFAULT_SCORING);

  // Questions state
  const [questions, setQuestions] = React.useState<QuizQuestionInput[]>([]);
  const [debouncedQuestions, setDebouncedQuestions] = React.useState<QuizQuestionInput[]>([]);
  const [previewMode, setPreviewMode] = React.useState<'desktop' | 'phone'>('desktop');
  const [uploadingKey, setUploadingKey] = React.useState<string | null>(null);
  const [saving, setSaving] = React.useState(false);
  const [publishOpen, setPublishOpen] = React.useState(false);
  const [publishError, setPublishError] = React.useState<string | null>(null);
  const [resultsOpen, setResultsOpen] = React.useState(false);
  const [bankOpen, setBankOpen] = React.useState(false);
  const [bankGrade, setBankGrade] = React.useState('');
  const [bankSubject, setBankSubject] = React.useState('');
  const [savingBank, setSavingBank] = React.useState(false);

  React.useEffect(() => {
    const data = detailQuery.data;
    if (!data) return;
    setTitle(data.quiz.title);
    setDescription(data.quiz.description ?? '');
    setDurationMinutes(String(data.quiz.durationMinutes ?? 45));
    setStartTime(toInputDateTime(data.quiz.startTime));
    setEndTime(toInputDateTime(data.quiz.endTime));
    setScoring(data.quiz.scoringConfig ?? DEFAULT_SCORING);
    setBankGrade(data.quiz.gradeLevel ?? '');
    setBankSubject(data.quiz.subject ?? '');
    const mapped = (data.questions ?? []).map(dtoToQuestionInput);
    setQuestions(mapped);
    setDebouncedQuestions(mapped);
  }, [detailQuery.data]);

  // Debounce 300ms cho Live KaTeX Preview
  React.useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedQuestions(questions);
    }, 300);
    return () => {
      window.clearTimeout(timer);
    };
  }, [questions]);

  const updateQuestion = (qIdx: number, updater: (q: QuizQuestionInput) => QuizQuestionInput) => {
    setQuestions((prev) => prev.map((q, i) => (i === qIdx ? updater(q) : q)));
  };

  const moveQuestion = (qIdx: number, dir: -1 | 1) => {
    setQuestions((prev) => {
      const target = qIdx + dir;
      if (target < 0 || target >= prev.length) return prev;
      const copy = [...prev];
      const [item] = copy.splice(qIdx, 1);
      copy.splice(target, 0, item);
      return copy;
    });
  };

  const removeQuestion = (qIdx: number) => {
    setQuestions((prev) => prev.filter((_, i) => i !== qIdx));
  };

  const handleUploadQuestionImage = async (qIdx: number, file?: File | null) => {
    if (!file) return;
    const key = `q-${qIdx}`;
    setUploadingKey(key);
    try {
      const res = await assessmentsApi.uploadQuizImage(quizId, file);
      updateQuestion(qIdx, (q) => ({
        ...q,
        imageUrl: res.data.url,
        imageWidth: res.data.width,
        imageHeight: res.data.height,
        pendingImage: null,
      }));
      toast.success('Đã tải ảnh câu hỏi');
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể tải ảnh');
    } finally {
      setUploadingKey(null);
    }
  };

  const handleUploadOptionImage = async (qIdx: number, optIdx: number, file?: File | null) => {
    if (!file) return;
    const key = `q-${qIdx}-o-${optIdx}`;
    setUploadingKey(key);
    try {
      const res = await assessmentsApi.uploadQuizImage(quizId, file);
      updateQuestion(qIdx, (q) => ({
        ...q,
        options: q.options.map((opt, idx) =>
          idx === optIdx
            ? {
                ...opt,
                imageUrl: res.data.url,
                imageWidth: res.data.width,
                imageHeight: res.data.height,
                pendingImage: null,
              }
            : opt
        ),
      }));
      toast.success('Đã tải ảnh đáp án');
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể tải ảnh');
    } finally {
      setUploadingKey(null);
    }
  };

  const saveAll = async (silent = false): Promise<boolean> => {
    if (!title.trim()) {
      toast.error('Tên đề không được để trống');
      return false;
    }
    setSaving(true);
    setPublishError(null);
    try {
      await assessmentsApi.updateQuiz(quizId, {
        title: title.trim(),
        description: description.trim() || undefined,
        durationMinutes: Number(durationMinutes || 45),
        startTime: startTime || null,
        endTime: endTime || null,
        scoringConfig: scoring,
      });
      await assessmentsApi.replaceQuizQuestions(quizId, questions);
      await qc.invalidateQueries({ queryKey: queryKeys.quizPreview(quizId) });
      void qc.invalidateQueries({ queryKey: ['teacher', 'quizzes'] });
      if (!silent) toast.success('Đã lưu nháp bài Quiz');
      return true;
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Không thể lưu bài Quiz';
      toast.error(msg);
      return false;
    } finally {
      setSaving(false);
    }
  };

  const handlePublish = async () => {
    setPublishError(null);
    const ok = await saveAll(true);
    if (!ok) {
      setPublishOpen(false);
      return;
    }
    setSaving(true);
    try {
      await assessmentsApi.publishQuiz(quizId);
      toast.success('Đã xuất bản bài Quiz tới học viên');
      setPublishOpen(false);
      await qc.invalidateQueries({ queryKey: queryKeys.quizPreview(quizId) });
      void qc.invalidateQueries({ queryKey: ['teacher', 'quizzes'] });
      void qc.invalidateQueries({ queryKey: queryKeys.teacherTasks });
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Không thể xuất bản Quiz';
      setPublishError(msg);
      setPublishOpen(false);
      toast.error(msg);
    } finally {
      setSaving(false);
    }
  };

  const handleSaveToBank = async (e: React.FormEvent) => {
    e.preventDefault();
    const ok = await saveAll(true);
    if (!ok) return;
    setSavingBank(true);
    try {
      await assessmentsApi.saveToBank(quizId, {
        gradeLevel: bankGrade.trim() || undefined,
        subject: bankSubject.trim() || undefined,
      });
      toast.success('Đã lưu bản sao đề mẫu vào Kho Quiz');
      setBankOpen(false);
      void qc.invalidateQueries({ queryKey: ['teacher', 'quizzes', 'bank'] });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể lưu vào Kho Quiz');
    } finally {
      setSavingBank(false);
    }
  };

  if (detailQuery.isLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-10 w-60" />
        <Skeleton className="h-[500px] w-full" />
      </div>
    );
  }

  if (detailQuery.isError || !detailQuery.data) {
    return (
      <div className="space-y-4">
        <Button variant="ghost" size="sm" onClick={() => navigate('/teacher/quizzes')}>
          <ArrowLeft className="h-4 w-4" aria-hidden="true" />
          Quay lại danh sách Quiz
        </Button>
        <ErrorState
          message={detailQuery.error?.message ?? 'Không tìm thấy bài Quiz'}
          onRetry={() => void detailQuery.refetch()}
        />
      </div>
    );
  }

  const quiz = detailQuery.data.quiz;
  const missingCount = questions.reduce((acc, q) => {
    let n = q.pendingImage && !q.imageUrl ? 1 : 0;
    for (const o of q.options) {
      if (o.pendingImage && !o.imageUrl) n += 1;
    }
    return acc + n;
  }, 0);

  return (
      <div className="space-y-5">
        {/* Top bar */}
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Button variant="ghost" size="sm" onClick={() => navigate('/teacher/quizzes')}>
              <ArrowLeft className="h-4 w-4" aria-hidden="true" />
              Danh sách Quiz
            </Button>
            <StatusBadge status={quiz.published ? 'PUBLISHED' : 'DRAFT'} />
            {quiz.courseName && (
              <span className="text-xs font-medium text-muted-foreground">
                Lớp: {quiz.courseName}
              </span>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <Button variant="outline" size="sm" onClick={() => setBankOpen(true)}>
              <BookmarkPlus className="h-4 w-4" aria-hidden="true" />
              Lưu vào Kho Quiz
            </Button>

            {quiz.published && (
              <Button variant="outline" size="sm" onClick={() => setResultsOpen(true)}>
                <BarChart3 className="h-4 w-4" aria-hidden="true" />
                Kết quả
              </Button>
            )}

            <Button
              variant="outline"
              size="sm"
              disabled={saving}
              onClick={() => void saveAll(false)}
            >
              {saving ? (
                <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
              ) : (
                <Save className="h-4 w-4" aria-hidden="true" />
              )}
              Lưu nháp
            </Button>

            {!quiz.published && (
              <Button size="sm" disabled={saving} onClick={() => setPublishOpen(true)}>
                <Send className="h-4 w-4" aria-hidden="true" />
                Xuất bản
              </Button>
            )}
          </div>
        </div>

        {importWarnings.length > 0 && (
          <div
            role="status"
            className="flex items-start justify-between gap-3 rounded-lg border border-[#FEDF89] bg-[#FFFAEB] px-4 py-3 text-xs text-[#B54708]"
          >
            <div className="space-y-1">
              <div className="flex items-center gap-1.5 font-semibold">
                <AlertTriangle className="h-4 w-4 shrink-0" aria-hidden="true" />
                Lưu ý khi đọc tệp import ({importWarnings.length} cảnh báo cần rà soát)
              </div>
              <ul className="list-disc pl-5 space-y-0.5">
                {importWarnings.map((w, i) => (
                  <li key={i}>{w}</li>
                ))}
              </ul>
            </div>
            <button
              type="button"
              aria-label="Đóng cảnh báo import"
              onClick={() => setImportWarnings([])}
              className="rounded p-1 hover:bg-[#FEDF89]/40 cursor-pointer"
            >
              <X className="h-4 w-4" aria-hidden="true" />
            </button>
          </div>
        )}

        {(publishError || missingCount > 0) && (
          <div
            role="alert"
            className="flex items-start gap-2.5 rounded-lg border border-[#FECDCA] bg-[#FEF3F2] px-4 py-3 text-sm text-[#B42318]"
          >
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
            <div>
              {publishError && <div className="font-semibold">{publishError}</div>}
              {missingCount > 0 && (
                <div className="text-xs">
                  Đang có <strong>{missingCount}</strong> ảnh tham chiếu chưa được tải lên. Hãy chọn ảnh cho các mục đánh dấu đỏ trước khi xuất bản.
                </div>
              )}
            </div>
          </div>
        )}

        {/* Quiz metadata + Scoring Config */}
        <Card>
          <CardContent className="p-4 space-y-4">
            <div className="grid grid-cols-1 gap-3 md:grid-cols-12">
              <div className="space-y-1 md:col-span-4">
                <Label htmlFor="qb-title">Tên bài Quiz *</Label>
                <Input
                  id="qb-title"
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                />
              </div>
              <div className="space-y-1 md:col-span-2">
                <Label htmlFor="qb-dur">Thời lượng (phút)</Label>
                <Input
                  id="qb-dur"
                  type="number"
                  min={1}
                  max={600}
                  value={durationMinutes}
                  onChange={(e) => setDurationMinutes(e.target.value)}
                />
              </div>
              <div className="space-y-1 md:col-span-3">
                <Label htmlFor="qb-start">Giờ mở (tùy chọn)</Label>
                <Input
                  id="qb-start"
                  type="datetime-local"
                  value={startTime}
                  onChange={(e) => setStartTime(e.target.value)}
                />
              </div>
              <div className="space-y-1 md:col-span-3">
                <Label htmlFor="qb-end">Giờ đóng (bắt buộc khi xuất bản)</Label>
                <Input
                  id="qb-end"
                  type="datetime-local"
                  value={endTime}
                  onChange={(e) => setEndTime(e.target.value)}
                />
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-4 border-t border-border pt-3 text-xs">
              <span className="font-semibold text-foreground">Trọng số điểm THPT:</span>
              <label className="flex items-center gap-1.5">
                <span className="text-muted-foreground">Phần I (MCQ):</span>
                <Input
                  type="number"
                  step="0.05"
                  min="0.05"
                  value={scoring.mcqPoints}
                  onChange={(e) =>
                    setScoring((s) => ({ ...s, mcqPoints: Number(e.target.value || 0.25) }))
                  }
                  className="h-7 w-20 text-xs tabular-nums"
                />
              </label>
              <label className="flex items-center gap-1.5">
                <span className="text-muted-foreground">Phần II (Đúng/Sai):</span>
                <Input
                  type="number"
                  step="0.1"
                  min="0.1"
                  value={scoring.trueFalsePoints}
                  onChange={(e) =>
                    setScoring((s) => ({ ...s, trueFalsePoints: Number(e.target.value || 1.0) }))
                  }
                  className="h-7 w-20 text-xs tabular-nums"
                />
              </label>
              <label className="flex items-center gap-1.5">
                <span className="text-muted-foreground">Phần III (Trả lời ngắn):</span>
                <Input
                  type="number"
                  step="0.05"
                  min="0.05"
                  value={scoring.shortAnswerPoints}
                  onChange={(e) =>
                    setScoring((s) => ({
                      ...s,
                      shortAnswerPoints: Number(e.target.value || 0.5),
                    }))
                  }
                  className="h-7 w-20 text-xs tabular-nums"
                />
              </label>
              <div className="flex items-center gap-2 ml-auto">
                <Switch
                  checked={scoring.normalizeToTen}
                  onCheckedChange={(v) => setScoring((s) => ({ ...s, normalizeToTen: v }))}
                />
                <span className="font-medium">Quy đổi thang điểm 10</span>
              </div>
            </div>
          </CardContent>
        </Card>

        {/* 2 Columns: Editor (left) + Live KaTeX Preview (right) */}
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          {/* Left: Question Editor */}
          <div className="lg:col-span-6 space-y-4">
            <div className="flex flex-wrap items-center gap-2">
              <Button
                type="button"
                size="sm"
                variant="outline"
                onClick={() => setQuestions((p) => [...p, createEmptyQuestion('MCQ')])}
              >
                <Plus className="h-4 w-4" aria-hidden="true" />
                Phần I · Trắc nghiệm
              </Button>
              <Button
                type="button"
                size="sm"
                variant="outline"
                onClick={() => setQuestions((p) => [...p, createEmptyQuestion('TRUE_FALSE')])}
              >
                <Plus className="h-4 w-4" aria-hidden="true" />
                Phần II · Đúng/Sai
              </Button>
              <Button
                type="button"
                size="sm"
                variant="outline"
                onClick={() => setQuestions((p) => [...p, createEmptyQuestion('SHORT_ANSWER')])}
              >
                <Plus className="h-4 w-4" aria-hidden="true" />
                Phần III · Trả lời ngắn
              </Button>
            </div>

            {questions.length === 0 ? (
              <Card>
                <CardContent className="py-12 text-center text-sm text-muted-foreground">
                  Chưa có câu hỏi nào. Hãy bấm các nút phía trên để thêm câu hỏi Phần I, II hoặc III.
                </CardContent>
              </Card>
            ) : (
              questions.map((q, qIdx) => {
                const missingQImg = Boolean(q.pendingImage && !q.imageUrl);
                return (
                  <Card
                    key={qIdx}
                    className={cn(missingQImg && 'border-[#B42318]')}
                  >
                    <CardHeader className="pb-3 flex flex-row items-center justify-between space-y-0">
                      <div className="flex items-center gap-2">
                        <span className="font-heading text-sm font-bold tabular-nums">
                          Câu {qIdx + 1}
                        </span>
                        <StatusBadge status={q.type} />
                      </div>
                      <div className="flex items-center gap-1">
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon"
                          aria-label="Di chuyển lên"
                          disabled={qIdx === 0}
                          onClick={() => moveQuestion(qIdx, -1)}
                        >
                          <ArrowUp className="h-4 w-4" aria-hidden="true" />
                        </Button>
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon"
                          aria-label="Di chuyển xuống"
                          disabled={qIdx === questions.length - 1}
                          onClick={() => moveQuestion(qIdx, 1)}
                        >
                          <ArrowDown className="h-4 w-4" aria-hidden="true" />
                        </Button>
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon"
                          aria-label="Xóa câu hỏi"
                          className="text-destructive"
                          onClick={() => removeQuestion(qIdx)}
                        >
                          <Trash2 className="h-4 w-4" aria-hidden="true" />
                        </Button>
                      </div>
                    </CardHeader>

                    <CardContent className="space-y-3">
                      <div className="space-y-1.5">
                        <Label>Nội dung câu hỏi (hỗ trợ LaTeX $...$, $$...$$)</Label>
                        <Textarea
                          rows={3}
                          value={q.content}
                          onChange={(e) =>
                            updateQuestion(qIdx, (cur) => ({ ...cur, content: e.target.value }))
                          }
                          placeholder="Ví dụ: Cho hàm số $y = x^3 - 3x + 1$..."
                        />
                      </div>

                      {/* Question Image */}
                      <div className="flex flex-wrap items-center gap-2">
                        <label className="inline-flex h-8 cursor-pointer items-center gap-1.5 rounded-md border border-border bg-card px-2.5 text-xs font-medium hover:bg-accent">
                          <ImagePlus className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
                          <span>
                            {uploadingKey === `q-${qIdx}` ? 'Đang tải...' : 'Chọn ảnh câu hỏi'}
                          </span>
                          <input
                            type="file"
                            accept="image/png,image/jpeg,image/webp"
                            className="hidden"
                            onChange={(e) => {
                              void handleUploadQuestionImage(qIdx, e.target.files?.[0]);
                              e.target.value = '';
                            }}
                          />
                        </label>

                        {missingQImg && (
                          <span className="text-xs font-semibold text-[#B42318]">
                            Thiếu ảnh: {q.pendingImage}
                          </span>
                        )}

                        {q.imageUrl && (
                          <div className="flex items-center gap-2 rounded-md border border-border bg-muted/40 px-2 py-1">
                            <img
                              src={q.imageUrl}
                              alt={`Ảnh câu ${qIdx + 1}`}
                              className="h-8 w-12 object-contain"
                            />
                            {q.imageWidth && q.imageHeight && (
                              <span className="text-[11px] text-muted-foreground tabular-nums">
                                {q.imageWidth}×{q.imageHeight}
                              </span>
                            )}
                            <button
                              type="button"
                              aria-label="Gỡ ảnh câu hỏi"
                              onClick={() =>
                                updateQuestion(qIdx, (cur) => ({
                                  ...cur,
                                  imageUrl: null,
                                  imageWidth: null,
                                  imageHeight: null,
                                }))
                              }
                              className="text-muted-foreground hover:text-destructive cursor-pointer"
                            >
                              <X className="h-3.5 w-3.5" aria-hidden="true" />
                            </button>
                          </div>
                        )}
                      </div>

                      {/* Type-specific inputs */}
                      {q.type === 'MCQ' && (
                        <div className="space-y-2">
                          <Label className="text-xs">Đáp án trắc nghiệm (chọn 1 đáp án đúng)</Label>
                          {q.options.map((opt: QuizOptionInput, oIdx: number) => {
                            const optLabel = opt.label || String.fromCharCode(65 + oIdx);
                            const missingOptImg = Boolean(opt.pendingImage && !opt.imageUrl);
                            return (
                              <div
                                key={oIdx}
                                className={cn(
                                  'flex flex-col gap-1.5 rounded-md border p-2',
                                  missingOptImg ? 'border-[#B42318]' : 'border-border'
                                )}
                              >
                                <div className="flex items-center gap-2">
                                  <button
                                    type="button"
                                    onClick={() =>
                                      updateQuestion(qIdx, (cur) => ({
                                        ...cur,
                                        options: cur.options.map((o, idx) => ({
                                          ...o,
                                          correct: idx === oIdx,
                                        })),
                                      }))
                                    }
                                    className={cn(
                                      'h-7 w-7 shrink-0 rounded-full border text-xs font-bold transition-colors cursor-pointer',
                                      opt.correct
                                        ? 'border-primary bg-primary text-primary-foreground'
                                        : 'border-border bg-card text-muted-foreground hover:bg-muted'
                                    )}
                                    title="Đánh dấu là đáp án đúng"
                                  >
                                    {optLabel}
                                  </button>
                                  <Input
                                    value={opt.content}
                                    onChange={(e) =>
                                      updateQuestion(qIdx, (cur) => ({
                                        ...cur,
                                        options: cur.options.map((o, idx) =>
                                          idx === oIdx ? { ...o, content: e.target.value } : o
                                        ),
                                      }))
                                    }
                                    placeholder={`Nội dung đáp án ${optLabel}`}
                                    className="h-8 text-xs"
                                  />
                                  <label className="inline-flex h-8 shrink-0 cursor-pointer items-center gap-1 rounded-md border border-border px-2 text-xs hover:bg-accent">
                                    <ImagePlus className="h-3.5 w-3.5" aria-hidden="true" />
                                    <input
                                      type="file"
                                      accept="image/png,image/jpeg,image/webp"
                                      className="hidden"
                                      onChange={(e) => {
                                        void handleUploadOptionImage(qIdx, oIdx, e.target.files?.[0]);
                                        e.target.value = '';
                                      }}
                                    />
                                  </label>
                                </div>
                                {(opt.imageUrl || missingOptImg) && (
                                  <div className="flex items-center gap-2 pl-9 text-xs">
                                    {missingOptImg && (
                                      <span className="text-[#B42318]">
                                        Thiếu ảnh: {opt.pendingImage}
                                      </span>
                                    )}
                                    {opt.imageUrl && (
                                      <div className="flex items-center gap-1.5">
                                        <img
                                          src={opt.imageUrl}
                                          alt={`Ảnh đáp án ${optLabel}`}
                                          className="h-8 w-12 object-contain rounded border border-border"
                                        />
                                        <button
                                          type="button"
                                          aria-label="Gỡ ảnh đáp án"
                                          onClick={() =>
                                            updateQuestion(qIdx, (cur) => ({
                                              ...cur,
                                              options: cur.options.map((o, idx) =>
                                                idx === oIdx
                                                  ? {
                                                      ...o,
                                                      imageUrl: null,
                                                      imageWidth: null,
                                                      imageHeight: null,
                                                    }
                                                  : o
                                              ),
                                            }))
                                          }
                                          className="text-muted-foreground hover:text-destructive cursor-pointer"
                                        >
                                          <X className="h-3.5 w-3.5" aria-hidden="true" />
                                        </button>
                                      </div>
                                    )}
                                  </div>
                                )}
                              </div>
                            );
                          })}
                        </div>
                      )}

                      {q.type === 'TRUE_FALSE' && (
                        <div className="space-y-2">
                          <Label className="text-xs">4 mệnh đề Đúng / Sai (a, b, c, d)</Label>
                          {q.options.map((opt, oIdx) => {
                            const stmtLabel = opt.label || String.fromCharCode(97 + oIdx);
                            return (
                              <div
                                key={oIdx}
                                className="flex items-center gap-2 rounded-md border border-border p-2"
                              >
                                <span className="w-6 text-center text-xs font-bold uppercase text-primary">
                                  {stmtLabel})
                                </span>
                                <Input
                                  value={opt.content}
                                  onChange={(e) =>
                                    updateQuestion(qIdx, (cur) => ({
                                      ...cur,
                                      options: cur.options.map((o, idx) =>
                                        idx === oIdx ? { ...o, content: e.target.value } : o
                                      ),
                                    }))
                                  }
                                  placeholder={`Mệnh đề ${stmtLabel}`}
                                  className="h-8 text-xs flex-1"
                                />
                                <div className="flex items-center gap-1.5 shrink-0">
                                  <Switch
                                    checked={opt.correct}
                                    onCheckedChange={(val) =>
                                      updateQuestion(qIdx, (cur) => ({
                                        ...cur,
                                        options: cur.options.map((o, idx) =>
                                          idx === oIdx ? { ...o, correct: val } : o
                                        ),
                                      }))
                                    }
                                  />
                                  <span className="w-8 text-xs font-semibold">
                                    {opt.correct ? 'Đúng' : 'Sai'}
                                  </span>
                                </div>
                              </div>
                            );
                          })}
                        </div>
                      )}

                      {q.type === 'SHORT_ANSWER' && (
                        <div className="space-y-1.5">
                          <Label>
                            Đáp án đúng (nhiều cách viết cách nhau bởi dấu <code>|</code>, ví dụ:{' '}
                            <code>-1,5|-1.5</code>)
                          </Label>
                          <Input
                            value={q.correctAnswer ?? ''}
                            onChange={(e) =>
                              updateQuestion(qIdx, (cur) => ({
                                ...cur,
                                correctAnswer: e.target.value,
                              }))
                            }
                            placeholder="-1,5|-1.5"
                          />
                        </div>
                      )}

                      <div className="space-y-1.5">
                        <Label className="text-xs text-muted-foreground">
                          Lời giải chi tiết (hiển thị sau khi học viên nộp bài)
                        </Label>
                        <Textarea
                          rows={2}
                          value={q.explanation ?? ''}
                          onChange={(e) =>
                            updateQuestion(qIdx, (cur) => ({
                              ...cur,
                              explanation: e.target.value,
                            }))
                          }
                          placeholder="Hướng dẫn giải..."
                        />
                      </div>
                    </CardContent>
                  </Card>
                );
              })
            )}
          </div>

          {/* Right: Live KaTeX Preview */}
          <div className="lg:col-span-6">
            <div className="sticky top-20 space-y-3">
              <div className="flex items-center justify-between rounded-lg border border-border bg-card px-4 py-2.5">
                <span className="font-heading text-sm font-semibold">
                  Xem trước trực tiếp (KaTeX)
                </span>
                <div className="inline-flex rounded-md border border-border bg-muted p-0.5">
                  <button
                    type="button"
                    onClick={() => setPreviewMode('desktop')}
                    className={cn(
                      'inline-flex items-center gap-1.5 rounded-sm px-2.5 py-1 text-xs font-medium cursor-pointer',
                      previewMode === 'desktop'
                        ? 'bg-card text-foreground shadow-xs'
                        : 'text-muted-foreground'
                    )}
                  >
                    <Monitor className="h-3.5 w-3.5" aria-hidden="true" />
                    Máy tính
                  </button>
                  <button
                    type="button"
                    onClick={() => setPreviewMode('phone')}
                    className={cn(
                      'inline-flex items-center gap-1.5 rounded-sm px-2.5 py-1 text-xs font-medium cursor-pointer',
                      previewMode === 'phone'
                        ? 'bg-card text-foreground shadow-xs'
                        : 'text-muted-foreground'
                    )}
                  >
                    <Smartphone className="h-3.5 w-3.5" aria-hidden="true" />
                    Điện thoại 360px
                  </button>
                </div>
              </div>

              <div
                className={cn(
                  'max-h-[75vh] overflow-y-auto rounded-xl border border-border bg-card p-4 space-y-4',
                  previewMode === 'phone' &&
                    'mx-auto w-full max-w-[360px] rounded-[24px] border-4 border-foreground/80'
                )}
              >
                {previewMode === 'phone' && (
                  <div className="border-b border-border pb-2 text-center text-[11px] font-medium text-muted-foreground">
                    Mô phỏng màn hình Android · 360px (fitCenter)
                  </div>
                )}

                {debouncedQuestions.length === 0 ? (
                  <p className="py-12 text-center text-sm text-muted-foreground">
                    Chưa có câu hỏi để xem trước.
                  </p>
                ) : (
                  debouncedQuestions.map((q, idx) => (
                    <div
                      key={idx}
                      className="rounded-lg border border-border bg-background/50 p-3.5 space-y-3"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-heading text-xs font-bold uppercase text-primary">
                          Câu {idx + 1}
                        </span>
                        <StatusBadge status={q.type} />
                      </div>

                      <MathText text={q.content || '(Chưa nhập nội dung câu hỏi)'} />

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
                              key={oIdx}
                              className={cn(
                                'rounded-md border px-3 py-2 text-xs space-y-1.5',
                                o.correct
                                  ? 'border-primary bg-accent/50'
                                  : 'border-border bg-card'
                              )}
                            >
                              <div className="flex items-start gap-2">
                                <span className="font-bold">
                                  {o.label || String.fromCharCode(65 + oIdx)}.
                                </span>
                                <MathText text={o.content || '—'} className="text-xs flex-1" />
                              </div>
                              {o.imageUrl && (
                                <img
                                  src={o.imageUrl}
                                  alt={`Ảnh đáp án ${oIdx + 1}`}
                                  className="max-h-[160px] w-full object-contain rounded bg-white p-1"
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
                              key={oIdx}
                              className="flex items-start justify-between gap-2 rounded-md border border-border bg-card px-3 py-2 text-xs"
                            >
                              <div className="flex items-start gap-1.5 min-w-0 flex-1">
                                <span className="font-bold uppercase">
                                  {o.label || String.fromCharCode(97 + oIdx)})
                                </span>
                                <MathText text={o.content || '—'} className="text-xs" />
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
                          <div className="font-semibold text-muted-foreground mb-1">Lời giải:</div>
                          <MathText text={q.explanation} className="text-xs" />
                        </div>
                      )}
                    </div>
                  ))
                )}
              </div>
            </div>
          </div>
        </div>

        <ConfirmDialog
          open={publishOpen}
          onOpenChange={setPublishOpen}
          title="Xuất bản bài Quiz"
          description="Sau khi xuất bản, học viên trong lớp sẽ nhận thông báo và có thể làm bài trong khung giờ đã cấu hình. Tiếp tục?"
          confirmLabel="Xuất bản ngay"
          loading={saving}
          onConfirm={handlePublish}
        />

        <QuizResultsDialog
          open={resultsOpen}
          onOpenChange={setResultsOpen}
          quizId={quizId}
        />

        <Dialog open={bankOpen} onOpenChange={setBankOpen}>
          <DialogContent className="max-w-md">
            <DialogHeader>
              <DialogTitle>Lưu vào Kho Quiz dùng chung</DialogTitle>
              <DialogDescription>
                Tạo bản sao đề mẫu độc lập trong Kho Quiz để tái sử dụng cho các lớp khác.
              </DialogDescription>
            </DialogHeader>
            <form onSubmit={handleSaveToBank} className="mt-4 space-y-4">
              <div className="space-y-1.5">
                <Label htmlFor="bank-grade">Khối lớp (tùy chọn)</Label>
                <Input
                  id="bank-grade"
                  maxLength={30}
                  value={bankGrade}
                  onChange={(e) => setBankGrade(e.target.value)}
                  placeholder="Ví dụ: 12, 11, Ôn thi THPT"
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="bank-subject">Môn học (tùy chọn)</Label>
                <Input
                  id="bank-subject"
                  maxLength={80}
                  value={bankSubject}
                  onChange={(e) => setBankSubject(e.target.value)}
                  placeholder="Ví dụ: Toán, Vật lý, Hóa học"
                />
              </div>
              <DialogFooter>
                <Button type="button" variant="outline" onClick={() => setBankOpen(false)}>
                  Hủy
                </Button>
                <Button type="submit" disabled={savingBank}>
                  {savingBank && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                  Lưu vào Kho Quiz
                </Button>
              </DialogFooter>
            </form>
          </DialogContent>
        </Dialog>
      </div>
  );
}
