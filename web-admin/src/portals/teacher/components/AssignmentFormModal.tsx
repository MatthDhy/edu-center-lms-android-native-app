import * as React from 'react';
import { AlertCircle, FileText, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { assessmentsApi } from '@/api/endpoints/assessments';
import type { AssignmentDto } from '@/api/types';
import { FileDropzone } from '@/components/shared/FileDropzone';
import { Button } from '@/components/ui/button';
import { Checkbox } from '@/components/ui/checkbox';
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
import { toInputDateTime } from '@/lib/format';

interface AssignmentFormModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  courseId: number;
  assignment?: AssignmentDto | null;
  onSaved?: () => void;
}

export function AssignmentFormModal({
  open,
  onOpenChange,
  courseId,
  assignment,
  onSaved,
}: AssignmentFormModalProps) {
  const editing = Boolean(assignment);
  const [title, setTitle] = React.useState('');
  const [description, setDescription] = React.useState('');
  const [deadline, setDeadline] = React.useState('');
  const [graded, setGraded] = React.useState(true);
  const [allowLate, setAllowLate] = React.useState(true);
  const [locked, setLocked] = React.useState(false);
  const [maxScore, setMaxScore] = React.useState('10');
  const [file, setFile] = React.useState<File | null>(null);
  const [loading, setLoading] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);

  React.useEffect(() => {
    if (!open) return;
    setError(null);
    setFile(null);
    if (assignment) {
      setTitle(assignment.title);
      setDescription(assignment.description ?? '');
      setDeadline(toInputDateTime(assignment.deadline));
      setGraded(assignment.graded);
      setAllowLate(assignment.allowLate ?? true);
      setLocked(assignment.locked ?? false);
      setMaxScore(assignment.maxScore != null ? String(assignment.maxScore) : '10');
    } else {
      setTitle('');
      setDescription('');
      setDeadline('');
      setGraded(true);
      setAllowLate(true);
      setLocked(false);
      setMaxScore('10');
    }
  }, [open, assignment]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim() || !deadline) {
      setError('Vui lòng nhập tiêu đề và hạn nộp bài tập');
      return;
    }
    setLoading(true);
    setError(null);
    try {
      if (editing && assignment) {
        await assessmentsApi.updateAssignment(assignment.id, {
          title: title.trim(),
          description: description.trim() || undefined,
          deadline,
          graded,
          maxScore: graded ? Number(maxScore || 10) : undefined,
          allowLate,
          locked,
        });
        toast.success('Đã cập nhật bài tập');
      } else {
        const fd = new FormData();
        fd.append('title', title.trim());
        if (description.trim()) fd.append('description', description.trim());
        fd.append('deadline', deadline);
        fd.append('graded', String(graded));
        fd.append('allowLate', String(allowLate));
        if (graded) fd.append('maxScore', String(Number(maxScore || 10)));
        if (file) fd.append('file', file);
        await assessmentsApi.createAssignment(courseId, fd);
        toast.success('Đã giao bài tập cho lớp');
      }
      onSaved?.();
      onOpenChange(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể lưu bài tập');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>{editing ? 'Sửa bài tập tự luận' : 'Giao bài tập tự luận mới'}</DialogTitle>
          <DialogDescription>
            Học viên sẽ nhận thông báo ngay khi bài tập được giao.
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
            <Label htmlFor="ass-title">Tiêu đề bài tập *</Label>
            <Input
              id="ass-title"
              maxLength={200}
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Ví dụ: Bài tập về nhà Chương 1 - Đạo hàm"
              required
            />
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="ass-desc">Yêu cầu / Hướng dẫn</Label>
            <Textarea
              id="ass-desc"
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Mô tả nội dung cần làm, cách trình bày..."
            />
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label htmlFor="ass-deadline">Hạn nộp *</Label>
              <Input
                id="ass-deadline"
                type="datetime-local"
                value={deadline}
                onChange={(e) => setDeadline(e.target.value)}
                required
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="ass-max-score">Điểm tối đa</Label>
              <Input
                id="ass-max-score"
                type="number"
                min={1}
                step="0.5"
                disabled={!graded}
                value={maxScore}
                onChange={(e) => setMaxScore(e.target.value)}
              />
            </div>
          </div>

          <div className="flex items-center gap-2.5">
            <Checkbox
              id="ass-graded"
              checked={graded}
              onCheckedChange={(v) => setGraded(Boolean(v))}
            />
            <Label htmlFor="ass-graded" className="cursor-pointer">
              Có chấm điểm (bỏ chọn nếu chỉ thu bài luyện tập không tính điểm)
            </Label>
          </div>

          <div className="space-y-2 rounded-md border border-border bg-muted/30 p-3">
            <div className="flex items-center gap-2.5">
              <Checkbox
                id="ass-allow-late"
                checked={allowLate}
                onCheckedChange={(v) => setAllowLate(Boolean(v))}
              />
              <Label htmlFor="ass-allow-late" className="cursor-pointer">
                Cho phép nộp trễ sau hạn
              </Label>
            </div>
            {editing && (
              <div className="flex items-center gap-2.5">
                <Checkbox
                  id="ass-locked"
                  checked={locked}
                  onCheckedChange={(v) => setLocked(Boolean(v))}
                />
                <Label htmlFor="ass-locked" className="cursor-pointer text-destructive">
                  Khóa nhận bài nộp ngay (học viên không thể nộp hoặc xóa bài)
                </Label>
              </div>
            )}
          </div>

          {!editing && (
            <div className="space-y-2">
              <Label>Tệp đề bài đính kèm (tùy chọn)</Label>
              <FileDropzone
                maxSizeMB={20}
                onFiles={(files) => setFile(files[0] ?? null)}
                title={file ? file.name : 'Chọn hoặc kéo thả tệp đề bài'}
                hint="PDF, DOCX, ảnh · Tối đa 20 MB"
              />
              {file && (
                <div className="flex items-center gap-2 text-xs text-foreground">
                  <FileText className="h-4 w-4 text-primary" aria-hidden="true" />
                  <span className="truncate font-medium">{file.name}</span>
                </div>
              )}
            </div>
          )}
          </DialogBody>

          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Hủy
            </Button>
            <Button type="submit" disabled={loading}>
              {loading && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
              {editing ? 'Lưu thay đổi' : 'Giao bài tập'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
