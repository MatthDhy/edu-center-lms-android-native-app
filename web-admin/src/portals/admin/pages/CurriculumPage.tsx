import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AlertCircle,
  BookOpen,
  Check,
  ChevronRight,
  FolderPlus,
  GitMerge,
  Loader2,
  Pencil,
  Plus,
  Sparkles,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import { toast } from 'sonner';
import { topicsApi } from '@/api/endpoints/topics';
import { queryKeys } from '@/api/query-keys';
import type { PendingTopicDto, TopicImportResultDto, TopicLevel, TopicNodeDto } from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { DateText } from '@/components/shared/DateText';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { FileDropzone } from '@/components/shared/FileDropzone';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import {
  Dialog,
  DialogBody,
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
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { cn } from '@/lib/cn';

const LEVEL_LABELS: Record<TopicLevel, string> = {
  SUBJECT: 'Môn học',
  GRADE: 'Khối lớp',
  CHAPTER: 'Chương',
  LESSON: 'Bài học',
};

interface TopicModalState {
  open: boolean;
  mode: 'create' | 'edit';
  level: TopicLevel;
  parentId: number | null;
  parentName?: string;
  target?: TopicNodeDto | null;
}

export function CurriculumPage() {
  const qc = useQueryClient();
  const [activeTab, setActiveTab] = React.useState('tree');
  const [selectedGradeId, setSelectedGradeId] = React.useState<number | null>(null);
  const [modal, setModal] = React.useState<TopicModalState>({
    open: false,
    mode: 'create',
    level: 'SUBJECT',
    parentId: null,
  });
  const [nameInput, setNameInput] = React.useState('');
  const [codeInput, setCodeInput] = React.useState('');
  const [orderInput, setOrderInput] = React.useState('');
  const [formError, setFormError] = React.useState<string | null>(null);
  const [saving, setSaving] = React.useState(false);

  const [deleteTarget, setDeleteTarget] = React.useState<TopicNodeDto | null>(null);
  const [deleting, setDeleting] = React.useState(false);

  // Import JSON/CSV & Nạp seed Toán GDPT 2018
  const [importOpen, setImportOpen] = React.useState(false);
  const [importFile, setImportFile] = React.useState<File | null>(null);
  const [importing, setImporting] = React.useState(false);
  const [importError, setImportError] = React.useState<string | null>(null);
  const [importResult, setImportResult] = React.useState<TopicImportResultDto | null>(null);
  const [seedConfirmOpen, setSeedConfirmOpen] = React.useState(false);
  const [seeding, setSeeding] = React.useState(false);

  // Duyệt / Gộp / Từ chối đề xuất GV
  const [approvingId, setApprovingId] = React.useState<number | null>(null);
  const [mergeTarget, setMergeTarget] = React.useState<PendingTopicDto | null>(null);
  const [mergeDestId, setMergeDestId] = React.useState('');
  const [merging, setMerging] = React.useState(false);
  const [rejectTarget, setRejectTarget] = React.useState<PendingTopicDto | null>(null);
  const [rejectReason, setRejectReason] = React.useState('');
  const [rejecting, setRejecting] = React.useState(false);

  const treeQuery = useQuery({
    queryKey: queryKeys.adminTopicTree(null),
    queryFn: () => topicsApi.adminTree(null).then((r) => r.data),
  });

  const pendingQuery = useQuery({
    queryKey: queryKeys.adminPendingTopics,
    queryFn: () => topicsApi.adminPending().then((r) => r.data),
  });

  const subjects = treeQuery.data ?? [];

  React.useEffect(() => {
    if (selectedGradeId != null) {
      const stillExists = subjects.some((s) =>
        s.children.some((g) => g.id === selectedGradeId)
      );
      if (stillExists) return;
    }
    const firstGrade = subjects.flatMap((s) => s.children)[0];
    setSelectedGradeId(firstGrade ? firstGrade.id : null);
  }, [subjects, selectedGradeId]);

  const selectedSubject = React.useMemo(
    () =>
      subjects.find((s) => s.children.some((g) => g.id === selectedGradeId)) ?? null,
    [subjects, selectedGradeId]
  );
  const selectedGrade = React.useMemo(
    () => selectedSubject?.children.find((g) => g.id === selectedGradeId) ?? null,
    [selectedSubject, selectedGradeId]
  );

  const invalidateTopics = () => {
    void qc.invalidateQueries({ queryKey: ['admin', 'topics'] });
    void qc.invalidateQueries({ queryKey: ['topics'] });
  };

  const approvedLessonOptions = React.useMemo(() => {
    const out: Array<{ id: number; parentId: number | null; label: string }> = [];
    for (const subj of subjects) {
      for (const grade of subj.children) {
        for (const ch of grade.children) {
          for (const ls of ch.children) {
            if (ls.status === 'APPROVED') {
              out.push({
                id: ls.id,
                parentId: ch.id,
                label: `${subj.name} › ${grade.name} › ${ch.name} › ${ls.name}`,
              });
            }
          }
        }
      }
    }
    return out;
  }, [subjects]);

  const mergeCandidates = React.useMemo(() => {
    if (!mergeTarget) return [];
    const sameChapter = approvedLessonOptions.filter((o) => o.parentId === mergeTarget.parentId);
    return sameChapter.length > 0 ? sameChapter : approvedLessonOptions;
  }, [approvedLessonOptions, mergeTarget]);

  const handleImportFile = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!importFile) {
      setImportError('Vui lòng chọn tệp .json hoặc .csv');
      return;
    }
    setImporting(true);
    setImportError(null);
    try {
      const res = await topicsApi.adminImportFile(importFile);
      setImportResult(res.data);
      toast.success(res.message || 'Đã import khung chương trình');
      invalidateTopics();
    } catch (err) {
      setImportError(err instanceof Error ? err.message : 'Không thể import khung chương trình');
    } finally {
      setImporting(false);
    }
  };

  const handleSeedMath = async () => {
    setSeeding(true);
    try {
      const res = await topicsApi.adminImportSeedMath();
      toast.success(res.message || 'Đã nạp khung Toán 10–12 (GDPT 2018)');
      setSeedConfirmOpen(false);
      invalidateTopics();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể nạp khung Toán mặc định');
    } finally {
      setSeeding(false);
    }
  };

  const handleApprovePending = async (item: PendingTopicDto) => {
    setApprovingId(item.id);
    try {
      await topicsApi.adminApprove(item.id);
      toast.success(`Đã duyệt bài "${item.name}" vào khung chuẩn`);
      invalidateTopics();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể duyệt bài đề xuất');
    } finally {
      setApprovingId(null);
    }
  };

  const handleMergePending = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!mergeTarget || !mergeDestId) return;
    setMerging(true);
    try {
      await topicsApi.adminMerge(mergeTarget.id, Number(mergeDestId));
      toast.success(`Đã gộp "${mergeTarget.name}" vào bài chuẩn`);
      setMergeTarget(null);
      setMergeDestId('');
      invalidateTopics();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể gộp bài đề xuất');
    } finally {
      setMerging(false);
    }
  };

  const handleRejectPending = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!rejectTarget) return;
    setRejecting(true);
    try {
      await topicsApi.adminReject(rejectTarget.id, rejectReason.trim());
      toast.success(`Đã từ chối đề xuất "${rejectTarget.name}"`);
      setRejectTarget(null);
      setRejectReason('');
      invalidateTopics();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể từ chối đề xuất');
    } finally {
      setRejecting(false);
    }
  };

  const openCreate = (level: TopicLevel, parentId: number | null, parentName?: string) => {
    setFormError(null);
    setNameInput('');
    setCodeInput('');
    setOrderInput('');
    setModal({ open: true, mode: 'create', level, parentId, parentName, target: null });
  };

  const openEdit = (node: TopicNodeDto) => {
    setFormError(null);
    setNameInput(node.name);
    setCodeInput(node.code ?? '');
    setOrderInput(String(node.orderIndex));
    setModal({
      open: true,
      mode: 'edit',
      level: node.level,
      parentId: node.parentId,
      target: node,
    });
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError(null);
    const trimmed = nameInput.trim();
    if (!trimmed) {
      setFormError('Tên mục không được để trống');
      return;
    }
    const parsedOrder = orderInput.trim() === '' ? undefined : Number(orderInput.trim());
    if (parsedOrder !== undefined && (!Number.isInteger(parsedOrder) || parsedOrder < 0)) {
      setFormError('Thứ tự phải là số nguyên >= 0');
      return;
    }

    setSaving(true);
    try {
      if (modal.mode === 'create') {
        const res = await topicsApi.adminCreate({
          parentId: modal.parentId,
          level: modal.level,
          code: codeInput.trim() || null,
          name: trimmed,
          orderIndex: parsedOrder,
        });
        toast.success(`Đã thêm ${LEVEL_LABELS[modal.level].toLowerCase()}`);
        if (modal.level === 'GRADE') {
          setSelectedGradeId(res.data.id);
        }
      } else if (modal.target) {
        await topicsApi.adminUpdate(modal.target.id, {
          name: trimmed,
          code: codeInput.trim() || null,
          orderIndex: parsedOrder,
        });
        toast.success('Đã cập nhật');
      }
      invalidateTopics();
      setModal((prev) => ({ ...prev, open: false }));
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'Không thể lưu mục khung chương trình');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    try {
      await topicsApi.adminDelete(deleteTarget.id);
      toast.success(`Đã xóa "${deleteTarget.name}"`);
      setDeleteTarget(null);
      invalidateTopics();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể xóa mục này');
    } finally {
      setDeleting(false);
    }
  };

  const pendingItems = pendingQuery.data ?? [];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Khung chương trình chuẩn"
        description="Quản lý cây Môn → Khối → Chương → Bài dùng chung cho tài liệu và ngân hàng câu hỏi."
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <Button
              size="sm"
              variant="outline"
              onClick={() => {
                setImportFile(null);
                setImportError(null);
                setImportResult(null);
                setImportOpen(true);
              }}
            >
              <Upload className="h-4 w-4" aria-hidden="true" />
              Import khung (JSON/CSV)
            </Button>
            <Button size="sm" variant="outline" onClick={() => setSeedConfirmOpen(true)}>
              <Sparkles className="h-4 w-4" aria-hidden="true" />
              Nạp khung Toán 10–12 (GDPT 2018)
            </Button>
            <Button size="sm" onClick={() => openCreate('SUBJECT', null)}>
              <Plus className="h-4 w-4" aria-hidden="true" />
              Thêm Môn học
            </Button>
          </div>
        }
      />

      <Tabs value={activeTab} onValueChange={setActiveTab}>
        <TabsList>
          <TabsTrigger value="tree">Khung chương trình</TabsTrigger>
          <TabsTrigger value="pending">
            Chờ duyệt ({pendingItems.length})
          </TabsTrigger>
        </TabsList>

        <TabsContent value="tree" className="mt-4">
      {treeQuery.isLoading ? (
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-12">
          <Skeleton className="h-96 lg:col-span-4" />
          <Skeleton className="h-96 lg:col-span-8" />
        </div>
      ) : treeQuery.isError ? (
        <ErrorState
          message={treeQuery.error.message}
          onRetry={() => void treeQuery.refetch()}
        />
      ) : subjects.length === 0 ? (
        <EmptyState
          icon={BookOpen}
          title="Chưa có khung chương trình nào"
          description="Bắt đầu bằng việc tạo Môn học (VD: Toán học), sau đó thêm Khối lớp, Chương và Bài học."
          action={
            <Button size="sm" onClick={() => openCreate('SUBJECT', null)}>
              <Plus className="h-4 w-4" aria-hidden="true" />
              Thêm Môn học đầu tiên
            </Button>
          }
        />
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          {/* Cột trái: Môn -> Khối */}
          <Card className="lg:col-span-4 h-fit">
            <CardHeader className="pb-3">
              <CardTitle className="text-base">Môn học &amp; Khối lớp</CardTitle>
              <CardDescription>Chọn một Khối để quản lý Chương và Bài học.</CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              {subjects.map((subj) => (
                <div key={subj.id} className="rounded-md border border-border bg-muted/20 p-3 space-y-2">
                  <div className="flex items-center justify-between gap-2">
                    <div className="min-w-0">
                      <div className="truncate text-sm font-semibold text-foreground">
                        {subj.name}
                      </div>
                      {subj.code && (
                        <code className="text-[11px] font-mono text-muted-foreground">
                          {subj.code}
                        </code>
                      )}
                    </div>
                    <div className="flex items-center gap-1 shrink-0">
                      <Button
                        size="icon"
                        variant="ghost"
                        className="h-7 w-7"
                        aria-label={`Thêm khối cho ${subj.name}`}
                        onClick={() => openCreate('GRADE', subj.id, subj.name)}
                      >
                        <FolderPlus className="h-3.5 w-3.5" aria-hidden="true" />
                      </Button>
                      <Button
                        size="icon"
                        variant="ghost"
                        className="h-7 w-7"
                        aria-label={`Sửa ${subj.name}`}
                        onClick={() => openEdit(subj)}
                      >
                        <Pencil className="h-3.5 w-3.5" aria-hidden="true" />
                      </Button>
                      <Button
                        size="icon"
                        variant="ghost"
                        className="h-7 w-7 text-destructive hover:text-destructive"
                        aria-label={`Xóa ${subj.name}`}
                        onClick={() => setDeleteTarget(subj)}
                      >
                        <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                      </Button>
                    </div>
                  </div>

                  {subj.children.length === 0 ? (
                    <button
                      type="button"
                      onClick={() => openCreate('GRADE', subj.id, subj.name)}
                      className="w-full rounded border border-dashed border-border py-2 text-xs text-muted-foreground hover:bg-card hover:text-foreground cursor-pointer"
                    >
                      + Thêm Khối lớp
                    </button>
                  ) : (
                    <div className="space-y-1">
                      {subj.children.map((grade) => {
                        const active = grade.id === selectedGradeId;
                        return (
                          <div
                            key={grade.id}
                            className={cn(
                              'flex items-center justify-between gap-2 rounded-md border px-2.5 py-2 text-xs transition-colors',
                              active
                                ? 'border-primary bg-primary text-primary-foreground'
                                : 'border-border bg-card hover:bg-accent'
                            )}
                          >
                            <button
                              type="button"
                              onClick={() => setSelectedGradeId(grade.id)}
                              className="flex min-w-0 flex-1 items-center justify-between gap-2 text-left cursor-pointer"
                            >
                              <span className="truncate font-medium">{grade.name}</span>
                              <span
                                className={cn(
                                  'shrink-0 tabular-nums text-[11px]',
                                  active ? 'text-primary-foreground/80' : 'text-muted-foreground'
                                )}
                              >
                                {grade.children.length} chương
                              </span>
                            </button>
                            <div className="flex items-center gap-0.5 shrink-0">
                              <button
                                type="button"
                                aria-label={`Sửa ${grade.name}`}
                                onClick={() => openEdit(grade)}
                                className={cn(
                                  'rounded p-1 cursor-pointer',
                                  active
                                    ? 'hover:bg-primary-foreground/20'
                                    : 'text-muted-foreground hover:text-foreground'
                                )}
                              >
                                <Pencil className="h-3 w-3" aria-hidden="true" />
                              </button>
                              <button
                                type="button"
                                aria-label={`Xóa ${grade.name}`}
                                onClick={() => setDeleteTarget(grade)}
                                className={cn(
                                  'rounded p-1 cursor-pointer',
                                  active
                                    ? 'hover:bg-primary-foreground/20'
                                    : 'text-destructive hover:bg-destructive/10'
                                )}
                              >
                                <Trash2 className="h-3 w-3" aria-hidden="true" />
                              </button>
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>
              ))}
            </CardContent>
          </Card>

          {/* Cột phải: Chương -> Bài */}
          <Card className="lg:col-span-8">
            <CardHeader className="flex flex-row flex-wrap items-center justify-between gap-3 pb-4">
              <div>
                <CardTitle className="text-base">
                  {selectedGrade
                    ? `${selectedSubject?.name} · ${selectedGrade.name}`
                    : 'Chọn một Khối lớp bên trái'}
                </CardTitle>
                <CardDescription>
                  Cấu trúc Chương và Bài học áp dụng cho mọi lớp gắn khung này.
                </CardDescription>
              </div>
              {selectedGrade && (
                <Button
                  size="sm"
                  onClick={() => openCreate('CHAPTER', selectedGrade.id, selectedGrade.name)}
                >
                  <Plus className="h-4 w-4" aria-hidden="true" />
                  Thêm Chương
                </Button>
              )}
            </CardHeader>
            <CardContent className="space-y-4">
              {!selectedGrade ? (
                <EmptyState
                  icon={BookOpen}
                  title="Chưa chọn khối lớp"
                  description="Chọn hoặc tạo một khối lớp ở cột bên trái để bắt đầu dựng chương và bài học."
                />
              ) : selectedGrade.children.length === 0 ? (
                <EmptyState
                  icon={BookOpen}
                  title="Khối này chưa có Chương nào"
                  description="Thêm Chương I, Chương II... để giảng viên phân loại tài liệu và câu hỏi."
                  action={
                    <Button
                      size="sm"
                      onClick={() => openCreate('CHAPTER', selectedGrade.id, selectedGrade.name)}
                    >
                      <Plus className="h-4 w-4" aria-hidden="true" />
                      Thêm Chương đầu tiên
                    </Button>
                  }
                />
              ) : (
                selectedGrade.children.map((chapter) => (
                  <div
                    key={chapter.id}
                    className="rounded-lg border border-border bg-card overflow-hidden"
                  >
                    <div className="flex items-center justify-between gap-3 border-b border-border bg-muted/40 px-4 py-3">
                      <div className="min-w-0 flex items-center gap-2">
                        <span className="inline-flex h-6 min-w-6 items-center justify-center rounded bg-primary px-1.5 text-[11px] font-bold text-primary-foreground tabular-nums">
                          {chapter.orderIndex}
                        </span>
                        <div className="min-w-0">
                          <div className="truncate text-sm font-semibold text-foreground">
                            {chapter.name}
                          </div>
                          {chapter.code && (
                            <code className="text-[11px] font-mono text-muted-foreground">
                              {chapter.code}
                            </code>
                          )}
                        </div>
                      </div>
                      <div className="flex items-center gap-1 shrink-0">
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => openCreate('LESSON', chapter.id, chapter.name)}
                        >
                          <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                          Thêm Bài
                        </Button>
                        <Button
                          size="icon"
                          variant="ghost"
                          className="h-8 w-8"
                          aria-label={`Sửa ${chapter.name}`}
                          onClick={() => openEdit(chapter)}
                        >
                          <Pencil className="h-3.5 w-3.5" aria-hidden="true" />
                        </Button>
                        <Button
                          size="icon"
                          variant="ghost"
                          className="h-8 w-8 text-destructive hover:text-destructive"
                          aria-label={`Xóa ${chapter.name}`}
                          onClick={() => setDeleteTarget(chapter)}
                        >
                          <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                        </Button>
                      </div>
                    </div>

                    {chapter.children.length === 0 ? (
                      <div className="px-4 py-4 text-xs text-muted-foreground">
                        Chương này chưa có bài học nào. Bấm "+ Thêm Bài" để tạo.
                      </div>
                    ) : (
                      <div className="divide-y divide-border">
                        {chapter.children.map((lesson) => (
                          <div
                            key={lesson.id}
                            className="flex items-center justify-between gap-3 px-4 py-2.5 text-sm hover:bg-muted/20"
                          >
                            <div className="min-w-0 flex items-center gap-2.5">
                              <ChevronRight
                                className="h-3.5 w-3.5 shrink-0 text-muted-foreground"
                                aria-hidden="true"
                              />
                              <span className="text-xs font-medium text-muted-foreground tabular-nums">
                                #{lesson.orderIndex}
                              </span>
                              <span className="truncate font-medium text-foreground">
                                {lesson.name}
                              </span>
                              {lesson.code && (
                                <code className="hidden sm:inline rounded bg-muted px-1.5 py-0.5 text-[11px] font-mono text-muted-foreground">
                                  {lesson.code}
                                </code>
                              )}
                              {lesson.status === 'PENDING' && (
                                <StatusBadge status="PENDING" label="GV đề xuất" />
                              )}
                            </div>
                            <div className="flex items-center gap-1 shrink-0">
                              <Button
                                size="icon"
                                variant="ghost"
                                className="h-7 w-7"
                                aria-label={`Sửa ${lesson.name}`}
                                onClick={() => openEdit(lesson)}
                              >
                                <Pencil className="h-3.5 w-3.5" aria-hidden="true" />
                              </Button>
                              <Button
                                size="icon"
                                variant="ghost"
                                className="h-7 w-7 text-destructive hover:text-destructive"
                                aria-label={`Xóa ${lesson.name}`}
                                onClick={() => setDeleteTarget(lesson)}
                              >
                                <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                              </Button>
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                ))
              )}
            </CardContent>
          </Card>
        </div>
      )}
        </TabsContent>

        <TabsContent value="pending" className="mt-4">
          {pendingQuery.isLoading ? (
            <div className="space-y-3">
              <Skeleton className="h-20 w-full" />
              <Skeleton className="h-20 w-full" />
            </div>
          ) : pendingQuery.isError ? (
            <ErrorState
              message={pendingQuery.error.message}
              onRetry={() => void pendingQuery.refetch()}
            />
          ) : pendingItems.length === 0 ? (
            <EmptyState
              icon={BookOpen}
              title="Không có đề xuất nào chờ duyệt"
              description="Khi giảng viên đề xuất thêm bài học mới dưới một chương chuẩn, đề xuất sẽ hiển thị tại đây."
            />
          ) : (
            <div className="space-y-3">
              {pendingItems.map((item) => (
                <Card key={item.id}>
                  <CardContent className="flex flex-col gap-3 p-4 sm:flex-row sm:items-center sm:justify-between">
                    <div className="min-w-0 space-y-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="font-semibold text-sm text-foreground">
                          {item.name}
                        </span>
                        <StatusBadge status="PENDING" label="Chờ duyệt" />
                      </div>
                      <div className="text-xs text-muted-foreground">{item.path}</div>
                      <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted-foreground">
                        <span>
                          Đề xuất bởi:{' '}
                          <strong className="text-foreground">
                            {item.createdByName ?? 'Giảng viên'}
                          </strong>
                        </span>
                        <span>
                          · <DateText value={item.createdAt} mode="datetime" />
                        </span>
                        <span className="tabular-nums">
                          · {item.materialCount} tài liệu · {item.questionCount} câu hỏi đang gắn
                        </span>
                      </div>
                    </div>

                    <div className="flex flex-wrap items-center gap-2 shrink-0">
                      <Button
                        size="sm"
                        disabled={approvingId === item.id}
                        onClick={() => void handleApprovePending(item)}
                      >
                        {approvingId === item.id ? (
                          <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
                        ) : (
                          <Check className="h-3.5 w-3.5" aria-hidden="true" />
                        )}
                        Duyệt
                      </Button>
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() => {
                          setMergeTarget(item);
                          const same = approvedLessonOptions.filter(
                            (o) => o.parentId === item.parentId
                          );
                          const first = same[0] ?? approvedLessonOptions[0];
                          setMergeDestId(first ? String(first.id) : '');
                        }}
                      >
                        <GitMerge className="h-3.5 w-3.5" aria-hidden="true" />
                        Gộp vào bài chuẩn
                      </Button>
                      <Button
                        size="sm"
                        variant="outline"
                        className="text-destructive hover:text-destructive"
                        onClick={() => {
                          setRejectTarget(item);
                          setRejectReason('');
                        }}
                      >
                        <X className="h-3.5 w-3.5" aria-hidden="true" />
                        Từ chối
                      </Button>
                    </div>
                  </CardContent>
                </Card>
              ))}
            </div>
          )}
        </TabsContent>
      </Tabs>

      <Dialog open={modal.open} onOpenChange={(open) => setModal((p) => ({ ...p, open }))}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>
              {modal.mode === 'create'
                ? `Thêm ${LEVEL_LABELS[modal.level]}`
                : `Sửa ${LEVEL_LABELS[modal.level]}`}
            </DialogTitle>
            <DialogDescription>
              {modal.parentName
                ? `Thuộc: ${modal.parentName}`
                : 'Nhập tên, mã chuẩn (tùy chọn) và thứ tự hiển thị.'}
            </DialogDescription>
          </DialogHeader>

          <form onSubmit={handleSave} className="mt-4 flex min-h-0 flex-1 flex-col">
            <DialogBody className="space-y-4">
              {formError && (
                <div
                  role="alert"
                  className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
                >
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                  <span>{formError}</span>
                </div>
              )}

              <div className="space-y-1.5">
                <Label htmlFor="topic-name">Tên {LEVEL_LABELS[modal.level]} *</Label>
                <Input
                  id="topic-name"
                  maxLength={200}
                  value={nameInput}
                  onChange={(e) => setNameInput(e.target.value)}
                  placeholder="Ví dụ: Chương I. Ứng dụng đạo hàm"
                  required
                />
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="space-y-1.5">
                  <Label htmlFor="topic-code">Mã chuẩn (tùy chọn)</Label>
                  <Input
                    id="topic-code"
                    maxLength={40}
                    value={codeInput}
                    onChange={(e) => setCodeInput(e.target.value)}
                    placeholder="VD: TOAN_12_C1"
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="topic-order">Thứ tự</Label>
                  <Input
                    id="topic-order"
                    type="number"
                    min={0}
                    value={orderInput}
                    onChange={(e) => setOrderInput(e.target.value)}
                    placeholder="Tự tăng"
                  />
                </div>
              </div>
            </DialogBody>

            <DialogFooter>
              <Button
                type="button"
                variant="outline"
                onClick={() => setModal((p) => ({ ...p, open: false }))}
              >
                Hủy
              </Button>
              <Button type="submit" disabled={saving}>
                {saving && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                {modal.mode === 'create' ? 'Tạo mới' : 'Lưu thay đổi'}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title="Xóa mục khung chương trình"
        description={
          deleteTarget
            ? `Xóa "${deleteTarget.name}"? Nếu mục này còn mục con, lớp học, tài liệu hoặc câu hỏi đang tham chiếu, hệ thống sẽ từ chối (409).`
            : ''
        }
        confirmLabel="Xóa"
        variant="destructive"
        loading={deleting}
        onConfirm={handleDelete}
      />

      <ConfirmDialog
        open={seedConfirmOpen}
        onOpenChange={setSeedConfirmOpen}
        title="Nạp khung Toán 10–12 (GDPT 2018)"
        description="Hệ thống sẽ nạp bộ khung chuẩn Toán lớp 10, 11, 12 theo chương trình GDPT 2018. Thao tác an toàn nếu chạy lại nhiều lần (không tạo bản ghi trùng)."
        confirmLabel="Nạp khung chuẩn"
        loading={seeding}
        onConfirm={handleSeedMath}
      />

      {/* Dialog Import JSON / CSV */}
      <Dialog open={importOpen} onOpenChange={setImportOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>Import khung chương trình (JSON / CSV)</DialogTitle>
            <DialogDescription>
              Hỗ trợ JSON phân cấp (subjects → grades → chapters → lessons) hoặc CSV 4–5 cột
              (subject, grade, chapter, lesson, order_index).
            </DialogDescription>
          </DialogHeader>
          <form onSubmit={handleImportFile} className="mt-4 flex min-h-0 flex-1 flex-col">
            <DialogBody className="space-y-4">
              {importError && (
                <div
                  role="alert"
                  className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
                >
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                  <span>{importError}</span>
                </div>
              )}

              <FileDropzone
                accept=".json,.csv,application/json,text/csv"
                maxSizeMB={5}
                onFiles={(files) => {
                  setImportFile(files[0] ?? null);
                  setImportError(null);
                }}
                title={importFile ? importFile.name : 'Chọn hoặc kéo thả tệp .json hoặc .csv'}
                hint="Tối đa 5 MB · Tự động cập nhật idempotent theo mã code hoặc tên chuẩn hóa"
              />

              {importResult && (
                <div className="rounded-md border border-border bg-muted/30 p-3 text-xs space-y-1.5">
                  <div className="font-semibold text-foreground">
                    Kết quả: thêm {importResult.created}, cập nhật {importResult.updated}, giữ nguyên{' '}
                    {importResult.skipped} mục.
                  </div>
                  {importResult.warnings.length > 0 && (
                    <ul className="list-disc pl-4 text-muted-foreground max-h-28 overflow-y-auto space-y-0.5">
                      {importResult.warnings.map((w, idx) => (
                        <li key={idx}>{w}</li>
                      ))}
                    </ul>
                  )}
                </div>
              )}
            </DialogBody>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setImportOpen(false)}>
                Đóng
              </Button>
              <Button type="submit" disabled={importing || !importFile}>
                {importing && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                Import khung
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      {/* Dialog Gộp đề xuất */}
      <Dialog open={Boolean(mergeTarget)} onOpenChange={(o) => !o && setMergeTarget(null)}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>Gộp bài đề xuất vào bài chuẩn</DialogTitle>
            <DialogDescription>
              {mergeTarget
                ? `Chuyển toàn bộ ${mergeTarget.questionCount} câu hỏi và ${mergeTarget.materialCount} tài liệu từ "${mergeTarget.name}" sang bài chuẩn đã chọn.`
                : ''}
            </DialogDescription>
          </DialogHeader>
          <form onSubmit={handleMergePending} className="mt-4 flex min-h-0 flex-1 flex-col">
            <DialogBody className="space-y-3">
              <div className="space-y-1.5">
                <Label>Chọn bài học chuẩn đích *</Label>
                {mergeCandidates.length === 0 ? (
                  <p className="text-xs text-destructive">
                    Chưa có bài học chuẩn nào đã duyệt để gộp vào.
                  </p>
                ) : (
                  <Select value={mergeDestId} onValueChange={setMergeDestId}>
                    <SelectTrigger>
                      <SelectValue placeholder="Chọn bài học đích" />
                    </SelectTrigger>
                    <SelectContent>
                      {mergeCandidates.map((opt) => (
                        <SelectItem key={opt.id} value={String(opt.id)}>
                          {opt.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                )}
              </div>
            </DialogBody>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setMergeTarget(null)}>
                Hủy
              </Button>
              <Button type="submit" disabled={merging || !mergeDestId}>
                {merging && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                Xác nhận gộp
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      {/* Dialog Từ chối đề xuất */}
      <Dialog open={Boolean(rejectTarget)} onOpenChange={(o) => !o && setRejectTarget(null)}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>Từ chối bài đề xuất</DialogTitle>
            <DialogDescription>
              {rejectTarget
                ? `Xóa đề xuất "${rejectTarget.name}" và đưa các tài liệu/câu hỏi gắn kèm về "Chưa phân loại".`
                : ''}
            </DialogDescription>
          </DialogHeader>
          <form onSubmit={handleRejectPending} className="mt-4 flex min-h-0 flex-1 flex-col">
            <DialogBody className="space-y-3">
              <div className="space-y-1.5">
                <Label htmlFor="reject-reason">Lý do từ chối (gửi cho giảng viên)</Label>
                <Input
                  id="reject-reason"
                  maxLength={500}
                  value={rejectReason}
                  onChange={(e) => setRejectReason(e.target.value)}
                  placeholder="Ví dụ: Đã có bài tương tự trong Chương II"
                />
              </div>
            </DialogBody>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setRejectTarget(null)}>
                Hủy
              </Button>
              <Button type="submit" variant="destructive" disabled={rejecting}>
                {rejecting && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                Từ chối đề xuất
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>
    </div>
  );
}
