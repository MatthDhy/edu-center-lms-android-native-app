import * as React from 'react';
import { AlertCircle, Loader2, Trash2 } from 'lucide-react';
import { toast } from 'sonner';
import { coursesApi } from '@/api/endpoints/courses';
import type { LessonDto, LessonStatus } from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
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
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toInputDateTime } from '@/lib/format';

interface LessonFormModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  courseId?: number;
  lesson?: LessonDto | null;
  onSaved?: () => void;
}

export function LessonFormModal({
  open,
  onOpenChange,
  courseId,
  lesson,
  onSaved,
}: LessonFormModalProps) {
  const editing = Boolean(lesson);
  const [startTime, setStartTime] = React.useState('');
  const [endTime, setEndTime] = React.useState('');
  const [room, setRoom] = React.useState('');
  const [topic, setTopic] = React.useState('');
  const [status, setStatus] = React.useState<LessonStatus>('SCHEDULED');
  const [loading, setLoading] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);
  const [cancelOpen, setCancelOpen] = React.useState(false);

  React.useEffect(() => {
    if (!open) return;
    setError(null);
    if (lesson) {
      setStartTime(toInputDateTime(lesson.startTime));
      setEndTime(toInputDateTime(lesson.endTime));
      setRoom(lesson.room ?? '');
      setTopic(lesson.topic ?? '');
      setStatus(lesson.status);
    } else {
      setStartTime('');
      setEndTime('');
      setRoom('');
      setTopic('');
      setStatus('SCHEDULED');
    }
  }, [open, lesson]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!startTime || !endTime) {
      setError('Vui lòng chọn giờ bắt đầu và giờ kết thúc');
      return;
    }
    setLoading(true);
    setError(null);
    try {
      if (editing && lesson) {
        await coursesApi.updateLesson(lesson.id, {
          startTime,
          endTime,
          room: room.trim(),
          topic: topic.trim(),
          status,
        });
        toast.success('Đã cập nhật buổi học');
      } else if (courseId) {
        await coursesApi.addLesson(courseId, {
          startTime,
          endTime,
          room: room.trim() || undefined,
          topic: topic.trim() || undefined,
        });
        toast.success('Đã thêm buổi học mới');
      }
      onSaved?.();
      onOpenChange(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể lưu buổi học');
    } finally {
      setLoading(false);
    }
  };

  const handleCancelLesson = async () => {
    if (!lesson) return;
    setLoading(true);
    try {
      await coursesApi.cancelLesson(lesson.id);
      toast.success('Đã hủy buổi học');
      setCancelOpen(false);
      onSaved?.();
      onOpenChange(false);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể hủy buổi học');
    } finally {
      setLoading(false);
    }
  };

  return (
    <>
      <Dialog open={open} onOpenChange={onOpenChange}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>{editing ? 'Sửa buổi học' : 'Thêm buổi học mới'}</DialogTitle>
            <DialogDescription>
              Buổi học phải diễn ra trong cùng một ngày. Backend tự kiểm tra trùng phòng và trùng giảng viên.
            </DialogDescription>
          </DialogHeader>

          <form onSubmit={handleSubmit} className="mt-4 flex min-h-0 flex-1 flex-col">
            <DialogBody className="space-y-4">
            {error && (
              <div
                role="alert"
                className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2.5 text-sm text-destructive"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                <span>{error}</span>
              </div>
            )}

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="lesson-start">Bắt đầu *</Label>
                <Input
                  id="lesson-start"
                  type="datetime-local"
                  value={startTime}
                  onChange={(e) => setStartTime(e.target.value)}
                  required
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="lesson-end">Kết thúc *</Label>
                <Input
                  id="lesson-end"
                  type="datetime-local"
                  value={endTime}
                  onChange={(e) => setEndTime(e.target.value)}
                  required
                />
              </div>
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="lesson-room">Phòng học</Label>
                <Input
                  id="lesson-room"
                  value={room}
                  onChange={(e) => setRoom(e.target.value)}
                  placeholder="Ví dụ: P.301"
                />
              </div>
              {editing && (
                <div className="space-y-1.5">
                  <Label>Trạng thái</Label>
                  <Select value={status} onValueChange={(v) => setStatus(v as LessonStatus)}>
                    <SelectTrigger>
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="SCHEDULED">Sắp diễn ra (SCHEDULED)</SelectItem>
                      <SelectItem value="DONE">Đã hoàn thành (DONE)</SelectItem>
                      <SelectItem value="CANCELED">Đã hủy (CANCELED)</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
              )}
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="lesson-topic">Chủ đề buổi học</Label>
              <Input
                id="lesson-topic"
                value={topic}
                onChange={(e) => setTopic(e.target.value)}
                placeholder="Ví dụ: Chương 1 - Đạo hàm"
              />
            </div>
            </DialogBody>

            <DialogFooter className="sm:justify-between">
              {editing && lesson && lesson.status !== 'CANCELED' ? (
                <Button
                  type="button"
                  variant="destructive"
                  size="sm"
                  onClick={() => setCancelOpen(true)}
                >
                  <Trash2 className="h-4 w-4" aria-hidden="true" />
                  Hủy buổi
                </Button>
              ) : (
                <span />
              )}
              <div className="flex gap-2">
                <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                  Đóng
                </Button>
                <Button type="submit" disabled={loading}>
                  {loading && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                  Lưu buổi học
                </Button>
              </div>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={cancelOpen}
        onOpenChange={setCancelOpen}
        title="Hủy buổi học"
        description="Xác nhận chuyển buổi học này sang trạng thái Đã hủy (CANCELED)? Học viên trong lớp sẽ nhận thông báo."
        confirmLabel="Xác nhận hủy"
        variant="destructive"
        loading={loading}
        onConfirm={handleCancelLesson}
      />
    </>
  );
}
