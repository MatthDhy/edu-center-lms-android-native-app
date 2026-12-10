import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import { AlertCircle, Loader2, Search } from 'lucide-react';
import { toast } from 'sonner';
import { coursesApi } from '@/api/endpoints/courses';
import { usersApi } from '@/api/endpoints/users';
import { queryKeys } from '@/api/query-keys';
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

interface EnrollStudentsModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  courseId: number;
  enrolledIds: number[];
  onSaved?: () => void;
}

export function EnrollStudentsModal({
  open,
  onOpenChange,
  courseId,
  enrolledIds,
  onSaved,
}: EnrollStudentsModalProps) {
  const [search, setSearch] = React.useState('');
  const [picked, setPicked] = React.useState<number[]>([]);
  const [saving, setSaving] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);

  const studentsQuery = useQuery({
    queryKey: queryKeys.users({ role: 'STUDENT', status: 'ACTIVE' }),
    queryFn: () => usersApi.list({ role: 'STUDENT', status: 'ACTIVE' }).then((r) => r.data),
    enabled: open,
  });

  React.useEffect(() => {
    if (!open) return;
    setPicked([]);
    setSearch('');
    setError(null);
  }, [open]);

  const available = React.useMemo(() => {
    const q = search.trim().toLowerCase();
    return (studentsQuery.data ?? []).filter(
      (s) =>
        !enrolledIds.includes(s.id) &&
        (q === '' || s.fullName.toLowerCase().includes(q) || s.email.toLowerCase().includes(q))
    );
  }, [studentsQuery.data, enrolledIds, search]);

  const toggle = (id: number) => {
    setPicked((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  };

  const handleSubmit = async () => {
    if (picked.length === 0) return;
    setSaving(true);
    setError(null);
    try {
      await coursesApi.enroll(courseId, picked);
      toast.success(`Đã xếp ${picked.length} học viên vào lớp`);
      onSaved?.();
      onOpenChange(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể xếp học viên');
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>Xếp học viên vào lớp</DialogTitle>
          <DialogDescription>
            Chọn các học viên đang hoạt động chưa tham gia lớp học này.
          </DialogDescription>
        </DialogHeader>

        <div className="mt-4 flex min-h-0 flex-1 flex-col">
          <DialogBody className="space-y-3">
          {error && (
            <div
              role="alert"
              className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
            >
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              <span>{error}</span>
            </div>
          )}

          <div className="relative">
            <Search
              className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground"
              aria-hidden="true"
            />
            <Input
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Tìm theo họ tên hoặc email..."
              className="pl-9"
            />
          </div>

          <div className="max-h-72 overflow-y-auto divide-y divide-border rounded-md border border-border">
            {studentsQuery.isLoading ? (
              <div className="py-8 text-center text-sm text-muted-foreground">Đang tải...</div>
            ) : available.length === 0 ? (
              <div className="py-8 text-center text-sm text-muted-foreground">
                Không còn học viên nào khả dụng để xếp.
              </div>
            ) : (
              available.map((s) => {
                const checked = picked.includes(s.id);
                return (
                  <div
                    key={s.id}
                    onClick={() => toggle(s.id)}
                    className="flex items-center gap-3 px-3.5 py-2.5 hover:bg-muted/50 cursor-pointer"
                  >
                    <Checkbox
                      checked={checked}
                      onCheckedChange={() => toggle(s.id)}
                      onClick={(e) => e.stopPropagation()}
                    />
                    <div className="min-w-0 flex-1">
                      <div className="truncate text-sm font-medium">{s.fullName}</div>
                      <div className="truncate text-xs text-muted-foreground">{s.email}</div>
                    </div>
                  </div>
                );
              })
            )}
          </div>
          </DialogBody>

          <DialogFooter className="sm:items-center sm:justify-between">
            <span className="text-xs text-muted-foreground">
              Đã chọn: <strong className="tabular-nums text-foreground">{picked.length}</strong> học viên
            </span>
            <div className="flex gap-2">
              <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                Hủy
              </Button>
              <Button
                type="button"
                disabled={saving || picked.length === 0}
                onClick={() => void handleSubmit()}
              >
                {saving && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                Xếp vào lớp
              </Button>
            </div>
          </DialogFooter>
        </div>
      </DialogContent>
    </Dialog>
  );
}
