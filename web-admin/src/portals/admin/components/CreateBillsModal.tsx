import * as React from 'react';
import { AlertCircle, CheckCircle2, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { financeApi } from '@/api/endpoints/finance';
import type { CourseDto } from '@/api/types';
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
import { fmtMoney } from '@/lib/format';

interface CreateBillsModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  courses: CourseDto[];
  defaultCourseId?: number | null;
  onSaved?: () => void;
}

export function CreateBillsModal({
  open,
  onOpenChange,
  courses,
  defaultCourseId,
  onSaved,
}: CreateBillsModalProps) {
  const [courseId, setCourseId] = React.useState('');
  const [title, setTitle] = React.useState('');
  const [amount, setAmount] = React.useState('');
  const [dueDate, setDueDate] = React.useState('');
  const [loading, setLoading] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);
  const [result, setResult] = React.useState<{ created: number; skipped: number } | null>(null);

  React.useEffect(() => {
    if (!open) return;
    const validDefault =
      defaultCourseId && courses.some((c) => c.id === defaultCourseId)
        ? String(defaultCourseId)
        : '';
    setCourseId(validDefault);
    setTitle('');
    setAmount('');
    setDueDate('');
    setError(null);
    setResult(null);
  }, [open, defaultCourseId, courses]);

  React.useEffect(() => {
    if (open && courseId && !courses.some((c) => String(c.id) === courseId)) {
      setCourseId('');
    }
  }, [open, courses, courseId]);

  const selectedCourse = courses.find((c) => String(c.id) === courseId);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!courseId || !title.trim()) {
      setError('Vui lòng chọn lớp học và nhập tiêu đề khoản thu');
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const res = await financeApi.createBills({
        courseId: Number(courseId),
        title: title.trim(),
        amount: amount.trim() === '' ? undefined : Number(amount),
        dueDate: dueDate || undefined,
      });
      setResult(res.data);
      toast.success(`Đã tạo ${res.data.created} khoản học phí`);
      onSaved?.();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể tạo hóa đơn');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>Tạo hóa đơn học phí</DialogTitle>
          <DialogDescription>
            Tạo khoản thu cho toàn bộ học viên đang học trong lớp (tự bỏ qua nếu đã có cùng tiêu đề).
          </DialogDescription>
        </DialogHeader>

        {result ? (
          <div className="mt-4 flex min-h-0 flex-1 flex-col">
            <DialogBody className="space-y-4">
            <div className="flex items-start gap-2.5 rounded-md border border-[#ABEFC6] bg-[#ECFDF3] p-3.5 text-sm text-[#067647]">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              <span>
                Đã tạo <strong className="tabular-nums">{result.created}</strong> hóa đơn
                {result.skipped > 0
                  ? `, bỏ qua ${result.skipped} học viên đã có khoản cùng tiêu đề`
                  : ''}
                . Học viên đã nhận thông báo.
              </span>
            </div>
            </DialogBody>
            <DialogFooter>
              <Button type="button" onClick={() => onOpenChange(false)}>
                Đóng
              </Button>
            </DialogFooter>
          </div>
        ) : (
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
              <Label>Lớp học *</Label>
              <Select value={courseId} onValueChange={setCourseId}>
                <SelectTrigger>
                  <SelectValue placeholder="-- Chọn lớp học --" />
                </SelectTrigger>
                <SelectContent>
                  {courses.map((c) => (
                    <SelectItem key={c.id} value={String(c.id)}>
                      {c.courseName} ({c.studentCount} HV)
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="bill-title">Tiêu đề khoản thu *</Label>
              <Input
                id="bill-title"
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="Ví dụ: Học phí tháng 12/2026"
                required
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label htmlFor="bill-amount">Số tiền (VNĐ)</Label>
                <Input
                  id="bill-amount"
                  type="number"
                  min={0}
                  step={1000}
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  placeholder="Mặc định = học phí lớp"
                />
                {selectedCourse && amount === '' && (
                  <p className="text-[11px] text-muted-foreground">
                    Mặc định: {fmtMoney(selectedCourse.tuitionFee)}
                  </p>
                )}
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="bill-due">Hạn đóng</Label>
                <Input
                  id="bill-due"
                  type="date"
                  value={dueDate}
                  onChange={(e) => setDueDate(e.target.value)}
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
                Tạo hóa đơn
              </Button>
            </DialogFooter>
          </form>
        )}
      </DialogContent>
    </Dialog>
  );
}
