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
  CalendarClock,
  ChevronDown,
  ImagePlus,
  Loader2,
  Monitor,
  Plus,
  Save,
  Send,
  Shuffle,
  Smartphone,
  Trash2,
  X,
} from 'lucide-react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import { assessmentsApi } from '@/api/endpoints/assessments';
import { teacherApi } from '@/api/endpoints/teacher';
import { queryKeys } from '@/api/query-keys';
import type {
  QuestionDifficulty,
  QuestionType,
  QuizBlueprintDto,
  QuizMode,
  QuizOptionInput,
  QuizQuestionDto,
  QuizQuestionInput,
  RevealPolicy,
  ScoringConfigDto,
} from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { ErrorState } from '@/components/shared/ErrorState';
import { MathText } from '@/components/shared/MathText';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { TopicPicker } from '@/components/shared/TopicPicker';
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
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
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

const DIFFICULTIES: Array<{ value: QuestionDifficulty; label: string; short: string }> = [
  { value: 'NB', label: 'Nhận biết (NB)', short: 'NB' },
  { value: 'TH', label: 'Thông hiểu (TH)', short: 'TH' },
  { value: 'VD', label: 'Vận dụng (VD)', short: 'VD' },
  { value: 'VDC', label: 'Vận dụng cao (VDC)', short: 'VDC' },
];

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
    difficulty: q.difficulty ?? null,
    topicId: q.topicId ?? null,
    topic: q.topicPath ?? q.topicName ?? null,
    knowledgeNote: q.knowledgeNote ?? '',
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
  const [mode, setMode] = React.useState<QuizMode>('EXAM');
  const [revealPolicy, setRevealPolicy] = React.useState<RevealPolicy>('AFTER_END');
  const [revealAt, setRevealAt] = React.useState('');
  const [durationMinutes, setDurationMinutes] = React.useState('45');
  const [startTime, setStartTime] = React.useState('');
  const [endTime, setEndTime] = React.useState('');
  const [scoring, setScoring] = React.useState<ScoringConfigDto>(DEFAULT_SCORING);
  const [showDifficulty, setShowDifficulty] = React.useState(false);
  const [shuffleEnabled, setShuffleEnabled] = React.useState(false);
  const [blueprintCounts, setBlueprintCounts] = React.useState<Record<QuestionDifficulty, string>>({
    NB: '',
    TH: '',
    VD: '',
    VDC: '',
  });

  const courseIdForQuiz = detailQuery.data?.quiz.courseId ?? null;
  const courseQuery = useQuery({
    queryKey: queryKeys.teacherCourse(courseIdForQuiz ?? 0),
    queryFn: () => teacherApi.courseDetail(courseIdForQuiz!).then((r) => r.data),
    enabled: Boolean(courseIdForQuiz),
  });
  const quizResultsQuery = useQuery({
    queryKey: queryKeys.quizResults(quizId),
    queryFn: () => assessmentsApi.quizResults(quizId).then((r) => r.data),
    enabled: Boolean(detailQuery.data?.quiz.published && courseIdForQuiz),
  });
  const hasAttempts =
    (quizResultsQuery.data?.submittedCount ?? 0) +
      (quizResultsQuery.data?.inProgressCount ?? 0) >
    0;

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
  const [savingDeadline, setSavingDeadline] = React.useState(false);

  React.useEffect(() => {
    const data = detailQuery.data;
    if (!data) return;
    setTitle(data.quiz.title);
    setDescription(data.quiz.description ?? '');
    setMode(data.quiz.mode ?? 'EXAM');
    setRevealPolicy(data.quiz.revealPolicy ?? 'AFTER_END');
    setRevealAt(toInputDateTime(data.quiz.revealAt));
    setDurationMinutes(data.quiz.durationMinutes != null ? String(data.quiz.durationMinutes) : '');
    setStartTime(toInputDateTime(data.quiz.startTime));
    setEndTime(toInputDateTime(data.quiz.endTime));
    setScoring(data.quiz.scoringConfig ?? DEFAULT_SCORING);
    setShowDifficulty(
      data.quiz.showDifficultyToStudents ?? ((data.quiz.mode ?? 'EXAM') === 'PRACTICE')
    );
    setShuffleEnabled(Boolean(data.quiz.shuffleEnabled));
    const bp = data.quiz.blueprint?.counts ?? {};
    setBlueprintCounts({
      NB: bp.NB != null ? String(bp.NB) : '',
      TH: bp.TH != null ? String(bp.TH) : '',
      VD: bp.VD != null ? String(bp.VD) : '',
      VDC: bp.VDC != null ? String(bp.VDC) : '',
    });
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
    if (mode === 'EXAM' && (!durationMinutes || Number(durationMinutes) < 1)) {
      toast.error('Đề kiểm tra bắt buộc đặt thời lượng làm bài (>= 1 phút)');
      return false;
    }
    if (mode === 'EXAM' && revealPolicy === 'AT_TIME' && !revealAt) {
      toast.error('Vui lòng chọn thời điểm công bố đáp án');
      return false;
    }
    const bpCounts: Partial<Record<QuestionDifficulty, number>> = {};
    let hasBp = false;
    for (const d of DIFFICULTIES) {
      const raw = blueprintCounts[d.value].trim();
      if (raw !== '') {
        const n = Number(raw);
        if (!Number.isInteger(n) || n < 0) {
          toast.error(`Mục tiêu số câu ${d.short} phải là số nguyên >= 0`);
          return false;
        }
        bpCounts[d.value] = n;
        hasBp = true;
      }
    }
    const blueprintPayload: QuizBlueprintDto | null = hasBp
      ? { counts: bpCounts, byTopic: null }
      : null;

    setSaving(true);
    setPublishError(null);
    try {
      await assessmentsApi.updateQuiz(quizId, {
        title: title.trim(),
        description: description.trim() || undefined,
        durationMinutes: durationMinutes.trim() ? Number(durationMinutes) : null,
        startTime: startTime || null,
        endTime: endTime || null,
        scoringConfig: scoring,
        mode,
        revealPolicy: mode === 'PRACTICE' ? 'AFTER_SUBMIT' : revealPolicy,
        revealAt: mode === 'EXAM' && revealPolicy === 'AT_TIME' ? revealAt || null : null,
        showDifficultyToStudents: showDifficulty,
        blueprint: blueprintPayload,
        shuffleEnabled,
      });
      await assessmentsApi.replaceQuizQuestions(quizId, questions);
      await qc.invalidateQueries({ queryKey: queryKeys.quizPreview(quizId) });
      void qc.invalidateQueries({ queryKey: ['teacher', 'quizzes'] });
      if (detailQuery.data?.quiz.courseId) {
        void qc.invalidateQueries({ queryKey: queryKeys.courseQuizzes(detailQuery.data.quiz.courseId) });
      }
      void qc.invalidateQueries({ queryKey: queryKeys.teacherHome });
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
      if (detailQuery.data?.quiz.courseId) {
        void qc.invalidateQueries({ queryKey: queryKeys.courseQuizzes(detailQuery.data.quiz.courseId) });
      }
      void qc.invalidateQueries({ queryKey: queryKeys.teacherHome });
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
    if (!hasAttempts) {
      const ok = await saveAll(true);
      if (!ok) return;
    }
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

  const handleUpdateDeadlineOnly = async () => {
    setSavingDeadline(true);
    try {
      await assessmentsApi.updateQuizDeadline(quizId, endTime.trim() ? endTime.trim() : null);
      toast.success(
        endTime.trim() ? 'Đã cập nhật hạn nộp Quiz' : 'Đã bỏ giới hạn hạn nộp của Quiz'
      );
      await qc.invalidateQueries({ queryKey: queryKeys.quizPreview(quizId) });
      void qc.invalidateQueries({ queryKey: ['teacher', 'quizzes'] });
      void qc.invalidateQueries({ queryKey: queryKeys.teacherTasks });
      if (detailQuery.data?.quiz.courseId) {
        void qc.invalidateQueries({
          queryKey: queryKeys.courseQuizzes(detailQuery.data.quiz.courseId),
        });
      }
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể cập nhật hạn nộp');
    } finally {
      setSavingDeadline(false);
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

  const blueprintSummary = DIFFICULTIES
    .map((d) => ({ short: d.short, val: blueprintCounts[d.value].trim() }))
    .filter((x) => x.val !== '')
    .map((x) => `${x.short} ${x.val}`)
    .join(' · ');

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
            <StatusBadge status={mode} />
            {shuffleEnabled && (
              <span className="inline-flex items-center rounded-full bg-primary/10 px-2.5 py-0.5 text-[11px] font-semibold text-primary">
                Xáo đề
              </span>
            )}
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
                <Label htmlFor="qb-dur">
                  {mode === 'PRACTICE' ? 'Thời lượng (phút · tùy chọn)' : 'Thời lượng (phút) *'}
                </Label>
                <Input
                  id="qb-dur"
                  type="number"
                  min={1}
                  max={600}
                  placeholder={mode === 'PRACTICE' ? 'Không giới hạn' : '45'}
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
                <Label htmlFor="qb-end">
                  {mode === 'PRACTICE' ? 'Giờ đóng (tùy chọn)' : 'Giờ đóng (bắt buộc khi xuất bản)'}
                </Label>
                <div className="flex items-center gap-1.5">
                  <Input
                    id="qb-end"
                    type="datetime-local"
                    value={endTime}
                    onChange={(e) => setEndTime(e.target.value)}
                  />
                  {quiz.published && (
                    <Button
                      type="button"
                      size="sm"
                      variant="outline"
                      disabled={savingDeadline}
                      onClick={() => void handleUpdateDeadlineOnly()}
                      title="Cập nhật hạn nộp ngay cho quiz đã xuất bản"
                      className="shrink-0"
                    >
                      {savingDeadline ? (
                        <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
                      ) : (
                        <CalendarClock className="h-3.5 w-3.5" aria-hidden="true" />
                      )}
                      <span className="hidden sm:inline">Lưu hạn</span>
                    </Button>
                  )}
                </div>
              </div>
            </div>

            <div className="grid grid-cols-1 gap-3 border-t border-border pt-3 md:grid-cols-12">
              <div className="space-y-1 md:col-span-4">
                <Label>Chế độ Quiz</Label>
                <Select
                  value={mode}
                  onValueChange={(v) => {
                    const next = v as QuizMode;
                    setMode(next);
                    if (next === 'PRACTICE') {
                      setRevealPolicy('AFTER_SUBMIT');
                    } else if (revealPolicy === 'AFTER_SUBMIT') {
                      setRevealPolicy('AFTER_END');
                    }
                  }}
                >
                  <SelectTrigger aria-label="Chế độ Quiz">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="EXAM">Kiểm tra (1 lượt · tính bảng điểm)</SelectItem>
                    <SelectItem value="PRACTICE">Ôn tập (làm lại · kiểm tra từng câu)</SelectItem>
                  </SelectContent>
                </Select>
              </div>

              {mode === 'EXAM' ? (
                <>
                  <div className="space-y-1 md:col-span-4">
                    <Label>Chính sách mở đáp án</Label>
                    <Select
                      value={revealPolicy}
                      onValueChange={(v) => setRevealPolicy(v as RevealPolicy)}
                    >
                      <SelectTrigger aria-label="Chính sách mở đáp án">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="AFTER_END">Sau khi hết hạn đóng đề</SelectItem>
                        <SelectItem value="AFTER_SUBMIT">Ngay sau khi nộp bài</SelectItem>
                        <SelectItem value="AT_TIME">Vào thời điểm chỉ định</SelectItem>
                        <SelectItem value="MANUAL">Giảng viên công bố thủ công</SelectItem>
                      </SelectContent>
                    </Select>
                  </div>

                  {revealPolicy === 'AT_TIME' && (
                    <div className="space-y-1 md:col-span-4">
                      <Label htmlFor="qb-reveal-at">Thời điểm mở đáp án *</Label>
                      <Input
                        id="qb-reveal-at"
                        type="datetime-local"
                        value={revealAt}
                        onChange={(e) => setRevealAt(e.target.value)}
                      />
                    </div>
                  )}
                </>
              ) : (
                <div className="flex items-end md:col-span-8">
                  <p className="text-xs text-muted-foreground pb-2">
                    Chế độ Ôn tập: học viên được làm lại nhiều lượt, bấm “Kiểm tra đáp án” ngay từng câu, không giới hạn số lần thoát và không tính vào bảng điểm chính thức.
                  </p>
                </div>
              )}
            </div>

            {/* 2 thẻ cài đặt nổi bật: Xáo đề & Hiển thị độ khó */}
            <div className="grid grid-cols-1 gap-3 border-t border-border pt-3 sm:grid-cols-2">
              <div
                className={cn(
                  'flex items-center justify-between gap-3 rounded-lg border p-3 transition-colors',
                  shuffleEnabled
                    ? 'border-primary/40 bg-primary/5'
                    : 'border-border bg-muted/20'
                )}
              >
                <div className="min-w-0 space-y-0.5">
                  <div className="flex items-center gap-1.5 text-xs font-semibold text-foreground">
                    <Shuffle className="h-3.5 w-3.5 shrink-0 text-primary" aria-hidden="true" />
                    <span>Xáo đề cho học viên</span>
                    <span
                      className={cn(
                        'rounded-full px-1.5 py-0.5 text-[10px] font-semibold',
                        shuffleEnabled
                          ? 'bg-primary text-primary-foreground'
                          : 'bg-muted text-muted-foreground'
                      )}
                    >
                      {shuffleEnabled ? 'Đang bật' : 'Tắt'}
                    </span>
                  </div>
                  <p className="text-[11px] leading-snug text-muted-foreground">
                    {hasAttempts
                      ? 'Đã có học viên làm bài, không thể đổi cấu hình xáo đề.'
                      : 'Đảo thứ tự câu trong từng phần & đáp án A/B/C/D; đề gốc giữ nguyên.'}
                  </p>
                </div>
                <Switch
                  aria-label="Xáo đề cho học viên"
                  checked={shuffleEnabled}
                  disabled={hasAttempts}
                  onCheckedChange={setShuffleEnabled}
                />
              </div>

              <div
                className={cn(
                  'flex items-center justify-between gap-3 rounded-lg border p-3 transition-colors',
                  showDifficulty
                    ? 'border-primary/40 bg-primary/5'
                    : 'border-border bg-muted/20'
                )}
              >
                <div className="min-w-0 space-y-0.5">
                  <div className="flex items-center gap-1.5 text-xs font-semibold text-foreground">
                    <span>Hiển thị độ khó cho học viên</span>
                    <span
                      className={cn(
                        'rounded-full px-1.5 py-0.5 text-[10px] font-semibold',
                        showDifficulty
                          ? 'bg-primary text-primary-foreground'
                          : 'bg-muted text-muted-foreground'
                      )}
                    >
                      {showDifficulty ? 'Đang bật' : 'Tắt'}
                    </span>
                  </div>
                  <p className="text-[11px] leading-snug text-muted-foreground">
                    {mode === 'EXAM' && hasAttempts
                      ? 'Đã có học viên làm bài kiểm tra, không thể đổi.'
                      : 'Hiện nhãn NB / TH / VD / VDC trên từng câu hỏi khi học viên xem/làm.'}
                  </p>
                </div>
                <Switch
                  aria-label="Hiển thị độ khó cho học viên"
                  checked={showDifficulty}
                  disabled={mode === 'EXAM' && hasAttempts}
                  onCheckedChange={setShowDifficulty}
                />
              </div>
            </div>

            {/* Trọng số điểm THPT & Ma trận mục tiêu (thu gọn mặc định cho thoáng mắt) */}
            <details className="group rounded-lg border border-border bg-muted/20 text-xs">
              <summary className="flex cursor-pointer list-none items-center justify-between gap-2 px-3 py-2.5 font-medium text-foreground hover:bg-muted/40">
                <span>
                  Cấu hình nâng cao: Trọng số điểm THPT &amp; Ma trận độ khó
                  <span className="ml-2 font-normal text-muted-foreground">
                    (TN {scoring.mcqPoints} · Đ/S {scoring.trueFalsePoints} · TLN {scoring.shortAnswerPoints}
<<<<<<< HEAD
<<<<<<< HEAD
                    {scoring.normalizeToTen ? ' · Thang 10' : ''} · {questions.length} câu)
=======
                    {scoring.normalizeToTen ? ' · Thang 10' : ''} · {questions.length} câu
                    {blueprintSummary ? ` · Ma trận: ${blueprintSummary}` : ''})
>>>>>>> huy/work
=======
                    {scoring.normalizeToTen ? ' · Thang 10' : ''} · {questions.length} câu
                    {blueprintSummary ? ` · Ma trận: ${blueprintSummary}` : ''})
>>>>>>> huy/work
                  </span>
                </span>
                <ChevronDown
                  className="h-4 w-4 shrink-0 text-muted-foreground transition-transform group-open:rotate-180"
                  aria-hidden="true"
                />
              </summary>

              <div className="space-y-3 border-t border-border px-3 py-3">
                <div className="flex flex-wrap items-center gap-4">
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

                <div className="rounded-md border border-border bg-card p-3 space-y-2">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="font-semibold text-foreground">
                      Ma trận mục tiêu vs Thực tế (số câu theo mức độ)
                    </span>
                    <span className="text-[11px] text-muted-foreground tabular-nums">
                      Tổng câu hiện có: <strong>{questions.length}</strong>
                    </span>
                  </div>
                  <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-4">
                    {DIFFICULTIES.map((d) => {
                      const actual = questions.filter((qu) => qu.difficulty === d.value).length;
                      const targetRaw = blueprintCounts[d.value].trim();
                      const targetNum = targetRaw === '' ? null : Number(targetRaw);
                      const matched = targetNum != null && actual === targetNum;
                      const over = targetNum != null && actual > targetNum;
                      return (
                        <div
                          key={d.value}
                          className="rounded-md border border-border bg-background p-2 space-y-1.5"
                        >
                          <div className="flex items-center justify-between gap-1">
                            <span className="font-semibold text-foreground">{d.short}</span>
                            <span
                              className={cn(
                                'tabular-nums font-bold',
                                targetNum == null
                                  ? 'text-muted-foreground'
                                  : matched
                                    ? 'text-[#067647]'
                                    : over
                                      ? 'text-[#B42318]'
                                      : 'text-[#B54708]'
                              )}
                            >
                              {actual}
                              {targetNum != null ? ` / ${targetNum}` : ' câu'}
                            </span>
                          </div>
                          <Input
                            type="number"
                            min={0}
                            value={blueprintCounts[d.value]}
                            onChange={(e) =>
                              setBlueprintCounts((prev) => ({
                                ...prev,
                                [d.value]: e.target.value,
                              }))
                            }
                            placeholder="Mục tiêu"
                            className="h-7 text-xs tabular-nums"
                          />
                        </div>
                      );
                    })}
                  </div>
                </div>
              </div>
            </details>
          </CardContent>
        </Card>

        {/* 2 Columns: Editor (left) + Live KaTeX Preview (right) */}
        <div className="grid grid-cols-1 gap-6 xl:grid-cols-12">
          {/* Left: Question Editor */}
          <div className="min-w-0 xl:col-span-6 space-y-4">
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
                                <div className="inline-flex items-center gap-1 shrink-0" role="group" aria-label={`Đáp án mệnh đề ${stmtLabel}`}>
                                  <button
                                    type="button"
                                    title="Đúng"
                                    onClick={() =>
                                      updateQuestion(qIdx, (cur) => ({
                                        ...cur,
                                        options: cur.options.map((o, idx) =>
                                          idx === oIdx ? { ...o, correct: true } : o
                                        ),
                                      }))
                                    }
                                    className={`h-8 w-8 rounded-md text-xs font-bold transition-colors cursor-pointer ${
                                      opt.correct
                                        ? 'bg-[#079455] text-white shadow-xs'
                                        : 'border border-border bg-muted/50 text-muted-foreground hover:bg-muted'
                                    }`}
                                  >
                                    Đ
                                  </button>
                                  <button
                                    type="button"
                                    title="Sai"
                                    onClick={() =>
                                      updateQuestion(qIdx, (cur) => ({
                                        ...cur,
                                        options: cur.options.map((o, idx) =>
                                          idx === oIdx ? { ...o, correct: false } : o
                                        ),
                                      }))
                                    }
                                    className={`h-8 w-8 rounded-md text-xs font-bold transition-colors cursor-pointer ${
                                      !opt.correct
                                        ? 'bg-[#D92D20] text-white shadow-xs'
                                        : 'border border-border bg-muted/50 text-muted-foreground hover:bg-muted'
                                    }`}
                                  >
                                    S
                                  </button>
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

                      <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-12">
                        <div className="min-w-0 space-y-1 sm:col-span-4">
                          <Label className="text-xs text-muted-foreground">Độ khó</Label>
                          <Select
                            value={q.difficulty ?? 'NONE'}
                            onValueChange={(v) =>
                              updateQuestion(qIdx, (cur) => ({
                                ...cur,
                                difficulty: v === 'NONE' ? null : (v as QuestionDifficulty),
                              }))
                            }
                          >
                            <SelectTrigger className="h-9 text-xs">
                              <SelectValue placeholder="Chưa gán" />
                            </SelectTrigger>
                            <SelectContent>
                              <SelectItem value="NONE">Chưa gán</SelectItem>
                              {DIFFICULTIES.map((d) => (
                                <SelectItem key={d.value} value={d.value}>
                                  {d.label}
                                </SelectItem>
                              ))}
                            </SelectContent>
                          </Select>
                        </div>
                        <div className="min-w-0 space-y-1 sm:col-span-8">
                          <Label className="text-xs text-muted-foreground">
                            Chủ đề / Bài học
                          </Label>
                          <TopicPicker
                            curriculumRootId={courseQuery.data?.curriculumRootId ?? null}
                            value={q.topicId ?? null}
                            selectedLabel={q.topic ?? null}
                            allowPropose
                            onChange={(topicId, topicPath) =>
                              updateQuestion(qIdx, (cur) => ({
                                ...cur,
                                topicId,
                                topic: topicPath ?? null,
                              }))
                            }
                          />
                        </div>
                      </div>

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

                      <div className="space-y-1.5">
                        <Label className="text-xs text-muted-foreground">
                          Ghi chú kiến thức liên quan (hỗ trợ KaTeX · hiển thị ở “Kiến thức liên quan”)
                        </Label>
                        <Textarea
                          rows={2}
                          value={q.knowledgeNote ?? ''}
                          onChange={(e) =>
                            updateQuestion(qIdx, (cur) => ({
                              ...cur,
                              knowledgeNote: e.target.value,
                            }))
                          }
                          placeholder="Ví dụ: Công thức $(uv)' = u'v + uv'$"
                        />
                      </div>
                    </CardContent>
                  </Card>
                );
              })
            )}
          </div>

          {/* Right: Live KaTeX Preview */}
          <div className="min-w-0 xl:col-span-6">
            <div className="xl:sticky xl:top-20 space-y-3">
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
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <span className="font-heading text-xs font-bold uppercase text-primary">
                          Câu {idx + 1}
                        </span>
                        <div className="flex flex-wrap items-center gap-1.5">
                          {q.difficulty && <StatusBadge status={q.difficulty} />}
                          <StatusBadge status={q.type} />
                        </div>
                      </div>

                      {q.topic && (
                        <div className="text-[11px] font-medium text-muted-foreground">
                          Bài: {q.topic}
                        </div>
                      )}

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

                      {q.knowledgeNote && (
                        <div className="rounded-md border border-border bg-accent/40 px-3 py-2 text-xs">
                          <div className="font-semibold text-foreground mb-1">
                            Kiến thức liên quan:
                          </div>
                          <MathText text={q.knowledgeNote} className="text-xs" />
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
