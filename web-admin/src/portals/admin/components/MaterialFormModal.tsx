import * as React from 'react';
import { AlertCircle, FileText, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { coursesApi } from '@/api/endpoints/courses';
import type { MaterialDto } from '@/api/types';
import { FileDropzone } from '@/components/shared/FileDropzone';
import { TopicPicker } from '@/components/shared/TopicPicker';
import { Button } from '@/components/ui/button';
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
import { Textarea } from '@/components/ui/textarea';

interface MaterialFormModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  courseId: number;
  curriculumRootId?: number | null;
  defaultTopicId?: number | null;
  defaultTopicLabel?: string | null;
  material?: MaterialDto | null;
  allowPropose?: boolean;
  onSaved?: () => void;
}

export function MaterialFormModal({
  open,
  onOpenChange,
  courseId,
  curriculumRootId,
  defaultTopicId = null,
  defaultTopicLabel = null,
  material = null,
  allowPropose = false,
  onSaved,
}: MaterialFormModalProps) {
  const editing = Boolean(material);
  const [title, setTitle] = React.useState('');
  const [description, setDescription] = React.useState('');
  const [topicId, setTopicId] = React.useState<number | null>(null);
  const [topicLabel, setTopicLabel] = React.useState<string | null>(null);
  const [pageHint, setPageHint] = React.useState('');
  const [file, setFile] = React.useState<File | null>(null);
  const [loading, setLoading] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);

  React.useEffect(() => {
    if (!open) return;
    if (material) {
      setTitle(material.title);
      setDescription(material.description ?? '');
      setTopicId(material.topicId ?? null);
      setTopicLabel(
        material.topicName
          ? material.chapterName && material.chapterName !== material.topicName
            ? `${material.chapterName} › ${material.topicName}`
            : material.topicName
          : null
      );
      setPageHint(material.pageHint ?? '');
    } else {
      setTitle('');
      setDescription('');
      setTopicId(defaultTopicId ?? null);
      setTopicLabel(defaultTopicLabel ?? null);
      setPageHint('');
    }
    setFile(null);
    setError(null);
  }, [open, material, defaultTopicId, defaultTopicLabel]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) {
      setError('Vui lòng nhập tiêu đề tài liệu');
      return;
    }
    if (!editing && !file) {
      setError('Vui lòng chọn tệp tài liệu');
      return;
    }
    setLoading(true);
    setError(null);
    try {
      if (editing && material) {
        await coursesApi.updateMaterial(material.id, {
          title: title.trim(),
          description: description.trim(),
          topicId: topicId ?? undefined,
          clearTopic: topicId == null,
          pageHint: pageHint.trim(),
        });
        toast.success('Đã cập nhật thông tin tài liệu');
      } else if (file) {
        const fd = new FormData();
        fd.append('title', title.trim());
        if (description.trim()) fd.append('description', description.trim());
        if (topicId != null) fd.append('topicId', String(topicId));
        if (pageHint.trim()) fd.append('pageHint', pageHint.trim());
        fd.append('file', file);
        await coursesApi.addMaterial(courseId, fd);
        toast.success('Đã đăng tải tài liệu');
      }
      onSaved?.();
      onOpenChange(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể lưu tài liệu');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>{editing ? 'Cập nhật tài liệu' : 'Đăng tài liệu lớp học'}</DialogTitle>
          <DialogDescription>
            {editing
              ? 'Gắn hoặc đổi Bài học trong khung chương trình và gợi ý trang cho tài liệu.'
              : 'Hỗ trợ PDF, Word, PowerPoint, Excel, ZIP, ảnh (tối đa 20 MB).'}
          </DialogDescription>
        </DialogHeader>

        <form onSubmit={handleSubmit} className="mt-4 flex min-h-0 flex-1 flex-col">
          <DialogBody className="space-y-4">
            {error && (
              <div
                role="alert"
                className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                <span>{error}</span>
              </div>
            )}

            <div className="space-y-1.5">
              <Label htmlFor="mat-title">Tiêu đề *</Label>
              <Input
                id="mat-title"
                maxLength={200}
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="Ví dụ: Slide buổi 1 - Đạo hàm"
                required
              />
            </div>

            {curriculumRootId != null && (
              <div className="space-y-1.5">
                <Label>Gắn vào Chương / Bài học</Label>
                <TopicPicker
                  curriculumRootId={curriculumRootId}
                  value={topicId}
                  selectedLabel={topicLabel}
                  allowPropose={allowPropose}
                  onChange={(id, path) => {
                    setTopicId(id);
                    setTopicLabel(path ?? null);
                  }}
                />
              </div>
            )}

            <div className="space-y-1.5">
              <Label htmlFor="mat-page-hint">Gợi ý trang / mục (tùy chọn)</Label>
              <Input
                id="mat-page-hint"
                maxLength={120}
                value={pageHint}
                onChange={(e) => setPageHint(e.target.value)}
                placeholder="Ví dụ: xem trang 12, phần 2.1"
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="mat-desc">Mô tả</Label>
              <Textarea
                id="mat-desc"
                rows={2}
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Ghi chú thêm cho học viên..."
              />
            </div>

            {!editing && (
              <>
                <FileDropzone
                  maxSizeMB={20}
                  onFiles={(files) => setFile(files[0] ?? null)}
                  title={file ? file.name : 'Chọn hoặc kéo thả tệp tài liệu'}
                  hint="PDF, DOC, PPT, XLS, ZIP, ảnh · Tối đa 20 MB"
                />

                {file && (
                  <div className="flex items-center gap-2 text-xs text-foreground">
                    <FileText className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
                    <span className="truncate font-medium">{file.name}</span>
                  </div>
                )}
              </>
            )}
          </DialogBody>

          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Hủy
            </Button>
            <Button type="submit" disabled={loading}>
              {loading && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
              {editing ? 'Lưu thay đổi' : 'Đăng tài liệu'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
