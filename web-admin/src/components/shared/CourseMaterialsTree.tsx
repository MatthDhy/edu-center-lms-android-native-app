import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  BookOpen,
  ChevronDown,
  ChevronRight,
  ExternalLink,
  FileText,
  FolderOpen,
  Loader2,
  Pencil,
  Plus,
  Trash2,
} from 'lucide-react';
import { toast } from 'sonner';
import { coursesApi } from '@/api/endpoints/courses';
import { topicsApi } from '@/api/endpoints/topics';
import { queryKeys } from '@/api/query-keys';
import type { MaterialDto } from '@/api/types';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { DateText } from '@/components/shared/DateText';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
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

interface CourseMaterialsTreeProps {
  courseId: number;
  allowPropose?: boolean;
  onUploadClick: (defaultTopicId?: number | null, defaultTopicLabel?: string | null) => void;
  onEditMaterial: (material: MaterialDto) => void;
  onDeleteMaterial: (material: MaterialDto) => void;
  onCurriculumChanged?: () => void;
}

export function CourseMaterialsTree({
  courseId,
  allowPropose = false,
  onUploadClick,
  onEditMaterial,
  onDeleteMaterial,
  onCurriculumChanged,
}: CourseMaterialsTreeProps) {
  const qc = useQueryClient();
  const [collapsedChapters, setCollapsedChapters] = React.useState<Record<number, boolean>>({});
  const [pickCurrOpen, setPickCurrOpen] = React.useState(false);
  const [pickedCurrId, setPickedCurrId] = React.useState('NONE');
  const [savingCurr, setSavingCurr] = React.useState(false);

  const [proposeChapter, setProposeChapter] = React.useState<{ id: number; name: string } | null>(
    null
  );
  const [proposeName, setProposeName] = React.useState('');
  const [proposing, setProposing] = React.useState(false);

  const treeQuery = useQuery({
    queryKey: queryKeys.courseMaterialTree(courseId, false),
    queryFn: () => coursesApi.materialTree(courseId, false).then((r) => r.data),
    enabled: Number.isFinite(courseId) && courseId > 0,
  });

  const curriculaQuery = useQuery({
    queryKey: queryKeys.curricula,
    queryFn: () => topicsApi.curricula().then((r) => r.data),
    enabled: pickCurrOpen,
  });

  const tree = treeQuery.data;

  const openCurriculumDialog = () => {
    setPickedCurrId(
      tree?.curriculumRootId != null ? String(tree.curriculumRootId) : 'NONE'
    );
    setPickCurrOpen(true);
  };

  const handleSaveCurriculum = async () => {
    setSavingCurr(true);
    try {
      const nextId = pickedCurrId === 'NONE' ? null : Number(pickedCurrId);
      await coursesApi.updateCurriculum(courseId, nextId);
      toast.success('Đã cập nhật khung chương trình của lớp');
      setPickCurrOpen(false);
      void qc.invalidateQueries({ queryKey: ['courses', courseId] });
      void qc.invalidateQueries({ queryKey: queryKeys.course(courseId) });
      void qc.invalidateQueries({ queryKey: queryKeys.teacherCourse(courseId) });
      onCurriculumChanged?.();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể cập nhật khung chương trình');
    } finally {
      setSavingCurr(false);
    }
  };

  const handleProposeLesson = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!proposeChapter || !proposeName.trim()) return;
    setProposing(true);
    try {
      await topicsApi.proposeLesson({
        parentId: proposeChapter.id,
        name: proposeName.trim(),
      });
      toast.success('Đã gửi đề xuất bài học mới (Chờ duyệt)');
      setProposeChapter(null);
      setProposeName('');
      void qc.invalidateQueries({ queryKey: queryKeys.courseMaterialTree(courseId, false) });
      void qc.invalidateQueries({ queryKey: ['topics'] });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể đề xuất bài học');
    } finally {
      setProposing(false);
    }
  };

  const renderMaterialRow = (m: MaterialDto) => (
    <div
      key={m.id}
      className="flex flex-wrap items-center justify-between gap-3 px-4 py-2.5 text-sm hover:bg-muted/20"
    >
      <div className="min-w-0 flex-1 space-y-0.5">
        <div className="flex flex-wrap items-center gap-2">
          <FileText className="h-4 w-4 shrink-0 text-primary" aria-hidden="true" />
          <span className="font-medium text-foreground" title={m.title}>
            {m.title}
          </span>
          {m.pageHint && (
            <Badge variant="outline" className="text-[11px]" title={m.pageHint}>
              {m.pageHint}
            </Badge>
          )}
        </div>
        {(m.description || m.uploadedByName) && (
          <div className="flex flex-wrap items-center gap-2 pl-6 text-xs text-muted-foreground">
            {m.description && <span title={m.description}>{m.description}</span>}
            <span>
              · {m.uploadedByName || '—'} · <DateText value={m.createdAt} mode="datetime" />
            </span>
          </div>
        )}
      </div>

      <div className="flex items-center gap-1.5 shrink-0">
        <a
          href={m.fileUrl}
          target="_blank"
          rel="noreferrer"
          className="inline-flex h-8 items-center gap-1 rounded-md border border-border px-2.5 text-xs font-medium hover:bg-accent"
        >
          Tải xuống
          <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
        </a>
        <Button
          variant="outline"
          size="sm"
          onClick={() => onEditMaterial(m)}
        >
          <Pencil className="h-3.5 w-3.5" aria-hidden="true" />
          Phân loại / Sửa
        </Button>
        <Button
          variant="destructive"
          size="sm"
          onClick={() => onDeleteMaterial(m)}
        >
          <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
          Xóa
        </Button>
      </div>
    </div>
  );

  if (treeQuery.isLoading) {
    return <Skeleton className="h-52 w-full" />;
  }

  if (treeQuery.isError) {
    return (
      <ErrorState
        message={treeQuery.error.message}
        onRetry={() => void treeQuery.refetch()}
      />
    );
  }

  if (!tree) return null;

  return (
    <div className="space-y-4">
      {/* Thanh điều khiển khung chương trình */}
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-border bg-card px-4 py-3">
        <div className="flex items-center gap-2.5 min-w-0">
          <BookOpen className="h-4 w-4 shrink-0 text-primary" aria-hidden="true" />
          {tree.hasCurriculum ? (
            <div className="min-w-0">
              <div className="text-xs text-muted-foreground">Khung chương trình của lớp</div>
              <div
                className="truncate text-sm font-semibold text-foreground"
                title={tree.curriculumLabel ?? undefined}
              >
                {tree.curriculumLabel}
              </div>
            </div>
          ) : (
            <div className="text-xs text-muted-foreground">
              Chọn khung chương trình cho lớp để phân loại tài liệu theo Chương / Bài.
            </div>
          )}
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={openCurriculumDialog}>
            {tree.hasCurriculum ? 'Đổi khung chương trình' : 'Chọn khung chương trình'}
          </Button>
          <Button size="sm" onClick={() => onUploadClick(null, null)}>
            <Plus className="h-4 w-4" aria-hidden="true" />
            Đăng tài liệu chung
          </Button>
        </div>
      </div>

      {/* Cây Chương -> Bài */}
      {tree.hasCurriculum && (
        <div className="space-y-3">
          {tree.chapters.map((ch) => {
            const collapsed = Boolean(collapsedChapters[ch.chapterId]);
            const totalInChapter =
              ch.materials.length +
              ch.lessons.reduce((acc, ls) => acc + ls.materials.length, 0);
            return (
              <Card key={ch.chapterId} className="overflow-hidden">
                <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border bg-muted/40 px-4 py-2.5">
                  <button
                    type="button"
                    onClick={() =>
                      setCollapsedChapters((prev) => ({
                        ...prev,
                        [ch.chapterId]: !prev[ch.chapterId],
                      }))
                    }
                    className="flex min-w-0 flex-1 items-center gap-2 text-left cursor-pointer"
                  >
                    {collapsed ? (
                      <ChevronRight className="h-4 w-4 shrink-0 text-muted-foreground" />
                    ) : (
                      <ChevronDown className="h-4 w-4 shrink-0 text-muted-foreground" />
                    )}
                    <span className="truncate text-sm font-semibold text-foreground" title={ch.chapterName}>
                      {ch.chapterName}
                    </span>
                    <Badge variant="outline" className="tabular-nums text-[11px]">
                      {totalInChapter} tài liệu
                    </Badge>
                  </button>

                  <div className="flex items-center gap-1.5 shrink-0">
                    {allowPropose && (
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() => {
                          setProposeChapter({ id: ch.chapterId, name: ch.chapterName });
                          setProposeName('');
                        }}
                      >
                        <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                        Đề xuất bài mới
                      </Button>
                    )}
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() => onUploadClick(ch.chapterId, ch.chapterName)}
                    >
                      <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                      Upload vào chương
                    </Button>
                  </div>
                </div>

                {!collapsed && (
                  <CardContent className="p-0 divide-y divide-border">
                    {ch.materials.map(renderMaterialRow)}

                    {ch.lessons.map((ls) => (
                      <div key={ls.lessonId} className="bg-card">
                        <div className="flex items-center justify-between gap-2 bg-muted/15 px-4 py-2 pl-8">
                          <div className="flex items-center gap-2 min-w-0">
                            <FolderOpen
                              className="h-3.5 w-3.5 shrink-0 text-muted-foreground"
                              aria-hidden="true"
                            />
                            <span className="truncate text-xs font-semibold text-foreground" title={ls.lessonName}>
                              {ls.lessonName}
                            </span>
                            {ls.status === 'PENDING' && (
                              <StatusBadge status="PENDING" label="Chờ duyệt" className="text-[10px]" />
                            )}
                            <span className="text-[11px] text-muted-foreground tabular-nums">
                              ({ls.materials.length})
                            </span>
                          </div>

                          <Button
                            size="sm"
                            variant="ghost"
                            className="h-7 px-2 text-xs"
                            onClick={() =>
                              onUploadClick(ls.lessonId, `${ch.chapterName} › ${ls.lessonName}`)
                            }
                          >
                            <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                            Upload
                          </Button>
                        </div>

                        {ls.materials.length > 0 && (
                          <div className="divide-y divide-border pl-4">
                            {ls.materials.map(renderMaterialRow)}
                          </div>
                        )}
                      </div>
                    ))}
                  </CardContent>
                )}
              </Card>
            );
          })}
        </div>
      )}

      {/* Tài liệu chung / Chưa phân loại */}
      {tree.uncategorized.length > 0 ? (
        <Card className="overflow-hidden">
          <div className="flex items-center justify-between border-b border-border bg-muted/30 px-4 py-2.5">
            <span className="text-sm font-semibold text-foreground">
              {tree.hasCurriculum
                ? 'Tài liệu chung / Chưa phân loại'
                : 'Danh sách tài liệu lớp'}
            </span>
            <Badge variant="outline" className="tabular-nums text-[11px]">
              {tree.uncategorized.length} tài liệu
            </Badge>
          </div>
          <div className="divide-y divide-border">
            {tree.uncategorized.map(renderMaterialRow)}
          </div>
        </Card>
      ) : (
        !tree.hasCurriculum && (
          <EmptyState
            icon={FileText}
            title="Lớp chưa có tài liệu"
            description="Đăng slide bài giảng, đề cương hoặc tài liệu tham khảo cho lớp."
          />
        )
      )}

      {/* Dialog chọn khung chương trình cho lớp */}
      <Dialog open={pickCurrOpen} onOpenChange={setPickCurrOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>Chọn khung chương trình cho lớp</DialogTitle>
            <DialogDescription>
              Dùng cây Chương → Bài chuẩn để phân loại tài liệu và câu hỏi Quiz của lớp.
            </DialogDescription>
          </DialogHeader>
          <DialogBody className="mt-4 space-y-3">
            <Label>Khung chương trình (Môn · Khối)</Label>
            <Select value={pickedCurrId} onValueChange={setPickedCurrId}>
              <SelectTrigger>
                <SelectValue placeholder="-- Chưa gắn khung --" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="NONE">-- Chưa gắn khung --</SelectItem>
                {(curriculaQuery.data ?? []).map((c) => (
                  <SelectItem key={c.gradeTopicId} value={String(c.gradeTopicId)}>
                    {c.label} ({c.chapterCount} chương · {c.lessonCount} bài)
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </DialogBody>
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => setPickCurrOpen(false)}>
              Hủy
            </Button>
            <Button type="button" disabled={savingCurr} onClick={() => void handleSaveCurriculum()}>
              {savingCurr && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
              Lưu khung chương trình
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* Dialog đề xuất bài học mới cho GV */}
      <Dialog
        open={Boolean(proposeChapter)}
        onOpenChange={(open) => !open && setProposeChapter(null)}
      >
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>Đề xuất bài học mới</DialogTitle>
            <DialogDescription>
              Thuộc chương: {proposeChapter?.name}. Bài mới sẽ ở trạng thái Chờ duyệt để dùng ngay trong lớp của bạn.
            </DialogDescription>
          </DialogHeader>
          <form onSubmit={handleProposeLesson} className="mt-4 flex min-h-0 flex-1 flex-col">
            <DialogBody className="space-y-3">
              <div className="space-y-1.5">
                <Label htmlFor="propose-lesson-name">Tên bài học *</Label>
                <Input
                  id="propose-lesson-name"
                  maxLength={200}
                  value={proposeName}
                  onChange={(e) => setProposeName(e.target.value)}
                  placeholder="Ví dụ: Bài 1B. Cực trị hàm hợp"
                  required
                />
              </div>
            </DialogBody>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setProposeChapter(null)}>
                Hủy
              </Button>
              <Button type="submit" disabled={proposing}>
                {proposing && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                Gửi đề xuất
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>
    </div>
  );
}
