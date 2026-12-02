import * as React from 'react';
import { AlertCircle, FileText, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { coursesApi } from '@/api/endpoints/courses';
import { FileDropzone } from '@/components/shared/FileDropzone';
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
import { Textarea } from '@/components/ui/textarea';

interface MaterialFormModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  courseId: number;
  onSaved?: () => void;
}

export function MaterialFormModal({
  open,
  onOpenChange,
  courseId,
  onSaved,
}: MaterialFormModalProps) {
  const [title, setTitle] = React.useState('');
  const [description, setDescription] = React.useState('');
  const [file, setFile] = React.useState<File | null>(null);
  const [loading, setLoading] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);

  React.useEffect(() => {
    if (!open) return;
    setTitle('');
    setDescription('');
    setFile(null);
    setError(null);
  }, [open]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) {
      setError('Vui lòng nhập tiêu đề tài liệu');
      return;
    }
    if (!file) {
      setError('Vui lòng chọn tệp tài liệu');
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const fd = new FormData();
      fd.append('title', title.trim());
      if (description.trim()) fd.append('description', description.trim());
      fd.append('file', file);
      await coursesApi.addMaterial(courseId, fd);
      toast.success('Đã đăng tải tài liệu');
      onSaved?.();
      onOpenChange(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể tải lên tài liệu');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>Đăng tài liệu lớp học</DialogTitle>
          <DialogDescription>
            Hỗ trợ PDF, Word, PowerPoint, Excel, ZIP, ảnh (tối đa 20 MB).
          </DialogDescription>
        </DialogHeader>

        <form onSubmit={handleSubmit} className="mt-4 space-y-4">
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

          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Hủy
            </Button>
            <Button type="submit" disabled={loading}>
              {loading && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
              Đăng tài liệu
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
