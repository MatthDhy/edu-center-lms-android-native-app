import * as React from 'react';
import { AlertCircle, Info, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { coursesApi } from '@/api/endpoints/courses';
import type { CourseDto, UserDto } from '@/api/types';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Label } from '@/components/ui/label';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';

interface ChangeTeacherDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  course: CourseDto | null;
  teachers: UserDto[];
  onSaved?: () => void;
}

export function ChangeTeacherDialog({
  open,
  onOpenChange,
  course,
  teachers,
  onSaved,
}: ChangeTeacherDialogProps) {
  const [teacherId, setTeacherId] = React.useState('');
  const [loading, setLoading] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);

  React.useEffect(() => {
    if (!open || !course) return;
    setTeacherId(String(course.teacherId));
    setError(null);
  }, [open, course]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!course || !teacherId) return;
    setLoading(true);
    setError(null);
    try {
      await coursesApi.update(course.id, { teacherId: Number(teacherId) });
      toast.success('Đã cập nhật giảng viên phụ trách lớp');
      onSaved?.();
      onOpenChange(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể đổi giảng viên');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>Đổi giảng viên phụ trách</DialogTitle>
          <DialogDescription>
            {course ? `Lớp: ${course.courseName} (hiện tại: ${course.teacherName})` : ''}
          </DialogDescription>
        </DialogHeader>

        <form onSubmit={handleSubmit} className="mt-4 space-y-4">
          <div className="flex items-start gap-2 rounded-md border border-[#B2DDFF] bg-[#EFF8FF] p-3 text-xs text-[#175CD3]">
            <Info className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
            <span>
              Hệ thống sẽ tự động kiểm tra trùng lịch dạy các buổi sắp tới của giảng viên mới trước khi lưu.
            </span>
          </div>

          {error && (
            <div
              role="alert"
              className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2.5 text-sm text-destructive"
            >
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              <span>{error}</span>
            </div>
          )}

          <div className="space-y-1.5">
            <Label>Chọn giảng viên mới</Label>
            <Select value={teacherId} onValueChange={setTeacherId}>
              <SelectTrigger>
                <SelectValue placeholder="-- Chọn giảng viên --" />
              </SelectTrigger>
              <SelectContent>
                {teachers.map((t) => (
                  <SelectItem key={t.id} value={String(t.id)}>
                    {t.fullName} ({t.email})
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>

          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Hủy
            </Button>
            <Button
              type="submit"
              disabled={loading || !teacherId || Number(teacherId) === course?.teacherId}
            >
              {loading && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
              Xác nhận đổi giảng viên
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
