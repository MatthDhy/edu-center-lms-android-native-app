import * as React from 'react';
import { AlertCircle, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { coursesApi } from '@/api/endpoints/courses';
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
import { cn } from '@/lib/cn';
import { toIsoDate, WEEKDAYS } from '@/lib/format';

interface GenerateLessonsModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  courseId: number;
  defaultSessions?: number | null;
  onSaved?: () => void;
}

export function GenerateLessonsModal({
  open,
  onOpenChange,
  courseId,
  defaultSessions,
  onSaved,
}: GenerateLessonsModalProps) {
  const [startDate, setStartDate] = React.useState('');
  const [days, setDays] = React.useState<number[]>([]);
  const [startTime, setStartTime] = React.useState('18:00');
  const [endTime, setEndTime] = React.useState('19:30');
  const [room, setRoom] = React.useState('');
  const [topic, setTopic] = React.useState('');
  const [sessions, setSessions] = React.useState('12');
  const [loading, setLoading] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);

  React.useEffect(() => {
    if (!open) return;
    setError(null);
    setStartDate(toIsoDate(new Date()));
    setDays([]);
    setSessions(defaultSessions ? String(defaultSessions) : '12');
  }, [open, defaultSessions]);

  const toggleDay = (d: number) => {
    setDays((prev) => (prev.includes(d) ? prev.filter((x) => x !== d) : [...prev, d].sort()));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (days.length === 0) {
      setError('Chọn ít nhất 1 thứ trong tuần');
      return;
    }
    setLoading(true);
    try {
      const res = await coursesApi.generateLessons(courseId, {
        startDate,
        daysOfWeek: days,
        startTime,
        endTime,
        room: room.trim() || undefined,
        topic: topic.trim() || undefined,
        sessions: Number(sessions),
      });
      toast.success(`Đã sinh thành công ${res.data.length} buổi học`);
      onSaved?.();
      onOpenChange(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể sinh lịch học');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>Sinh lịch học lặp theo tuần</DialogTitle>
          <DialogDescription>
            Nếu có bất kỳ buổi nào trùng phòng hoặc trùng giảng viên, cả đợt sẽ được báo lỗi (409) để điều chỉnh.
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

          <div className="grid grid-cols-2 gap-3">
            <div className="space-y-1.5">
              <Label htmlFor="gen-start">Bắt đầu từ ngày *</Label>
              <Input
                id="gen-start"
                type="date"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                required
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="gen-sessions">Số buổi *</Label>
              <Input
                id="gen-sessions"
                type="number"
                min={1}
                max={200}
                value={sessions}
                onChange={(e) => setSessions(e.target.value)}
                required
              />
            </div>
          </div>

          <div className="space-y-1.5">
            <Label>Học vào các thứ *</Label>
            <div className="flex flex-wrap gap-2">
              {WEEKDAYS.map((name, idx) => {
                const dayNum = idx + 1;
                const active = days.includes(dayNum);
                return (
                  <button
                    key={dayNum}
                    type="button"
                    onClick={() => toggleDay(dayNum)}
                    className={cn(
                      'rounded-md border px-3 py-1.5 text-xs font-semibold transition-colors cursor-pointer',
                      active
                        ? 'border-primary bg-primary text-primary-foreground'
                        : 'border-border bg-card text-foreground hover:bg-accent'
                    )}
                  >
                    {name}
                  </button>
                );
              })}
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div className="space-y-1.5">
              <Label htmlFor="gen-stime">Giờ bắt đầu *</Label>
              <Input
                id="gen-stime"
                type="time"
                value={startTime}
                onChange={(e) => setStartTime(e.target.value)}
                required
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="gen-etime">Giờ kết thúc *</Label>
              <Input
                id="gen-etime"
                type="time"
                value={endTime}
                onChange={(e) => setEndTime(e.target.value)}
                required
              />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div className="space-y-1.5">
              <Label htmlFor="gen-room">Phòng học</Label>
              <Input
                id="gen-room"
                value={room}
                onChange={(e) => setRoom(e.target.value)}
                placeholder="P.301"
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="gen-topic">Chủ đề chung</Label>
              <Input
                id="gen-topic"
                value={topic}
                onChange={(e) => setTopic(e.target.value)}
                placeholder="Ôn tập chuyên đề"
              />
            </div>
          </div>
          </DialogBody>

          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Hủy
            </Button>
            <Button type="submit" disabled={loading}>
              {loading && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
              Tạo lịch học
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
