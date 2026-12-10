import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowRight, CalendarOff, Check, RefreshCw, X } from 'lucide-react';
import { toast } from 'sonner';
import { leaveApi } from '@/api/endpoints/leave';
import { queryKeys } from '@/api/query-keys';
import type { LeaveDto, LeaveStatus } from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { DataTable, type DataColumn } from '@/components/shared/DataTable';
import { DateText } from '@/components/shared/DateText';
import { ErrorState } from '@/components/shared/ErrorState';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatusBadge } from '@/components/shared/StatusBadge';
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
import { Textarea } from '@/components/ui/textarea';
import { fmtDateTime, fmtTime } from '@/lib/format';

const FILTERS: Array<{ value: '' | LeaveStatus; label: string }> = [
  { value: 'PENDING', label: 'Chờ duyệt' },
  { value: 'APPROVED', label: 'Đã duyệt' },
  { value: 'REJECTED', label: 'Từ chối' },
  { value: '', label: 'Tất cả' },
];

export function TeacherLeavePage() {
  const qc = useQueryClient();
  const [status, setStatus] = React.useState<'' | LeaveStatus>('PENDING');
  const [approveTarget, setApproveTarget] = React.useState<LeaveDto | null>(null);
  const [rejectTarget, setRejectTarget] = React.useState<LeaveDto | null>(null);
  const [rejectReason, setRejectReason] = React.useState('');
  const [busy, setBusy] = React.useState(false);

  const query = useQuery({
    queryKey: queryKeys.teacherLeave(status || undefined),
    queryFn: () => leaveApi.teacherList(status || undefined).then((r) => r.data),
  });

  const invalidate = () => {
    void qc.invalidateQueries({ queryKey: ['teacher', 'leave-requests'] });
    void qc.invalidateQueries({ queryKey: queryKeys.teacherHome });
  };

  const handleApprove = async () => {
    if (!approveTarget) return;
    setBusy(true);
    try {
      await leaveApi.approve(approveTarget.id);
      toast.success(`Đã duyệt đơn xin nghỉ của ${approveTarget.studentName}`);
      setApproveTarget(null);
      invalidate();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể duyệt đơn');
    } finally {
      setBusy(false);
    }
  };

  const handleReject = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!rejectTarget) return;
    if (!rejectReason.trim()) {
      toast.error('Vui lòng nhập lý do từ chối');
      return;
    }
    setBusy(true);
    try {
      await leaveApi.reject(rejectTarget.id, rejectReason.trim());
      toast.success(`Đã từ chối đơn của ${rejectTarget.studentName}`);
      setRejectTarget(null);
      setRejectReason('');
      invalidate();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể từ chối đơn');
    } finally {
      setBusy(false);
    }
  };

  const columns: DataColumn<LeaveDto>[] = [
    {
      key: 'student',
      header: 'Học viên',
      cell: (r) => <span className="font-semibold">{r.studentName}</span>,
    },
    {
      key: 'lesson',
      header: 'Buổi xin nghỉ',
      cell: (r) => (
        <div>
          <div className="font-medium">{r.courseName}</div>
          <div className="text-xs text-muted-foreground tabular-nums">
            {fmtDateTime(r.lessonStart)}
            {r.room ? ` · ${r.room}` : ''}
          </div>
        </div>
      ),
    },
    {
      key: 'makeup',
      header: 'Buổi học bù đã chọn',
      cell: (r) =>
        r.makeupLessonId ? (
          <div>
            <div className="inline-flex items-center gap-1 font-medium text-primary">
              <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
              {r.makeupCourseName}
            </div>
            <div className="text-xs text-muted-foreground tabular-nums">
              {fmtDateTime(r.makeupStart)}–{fmtTime(r.makeupEnd)}
              {r.makeupRoom ? ` · ${r.makeupRoom}` : ''}
            </div>
          </div>
        ) : (
          <span className="text-muted-foreground">—</span>
        ),
    },
    {
      key: 'reason',
      header: 'Lý do',
      cell: (r) => (
        <div className="max-w-xs space-y-0.5">
          <p className="line-clamp-2 text-sm" title={r.reason}>
            {r.reason}
          </p>
          {r.rejectReason && (
            <p className="text-xs text-[#B42318]">Từ chối: {r.rejectReason}</p>
          )}
        </div>
      ),
    },
    {
      key: 'status',
      header: 'Trạng thái',
      cell: (r) => <StatusBadge status={r.status} />,
    },
    {
      key: 'createdAt',
      header: 'Gửi lúc',
      cell: (r) => (
        <DateText value={r.createdAt} mode="datetime" className="text-xs text-muted-foreground" />
      ),
    },
    {
      key: 'actions',
      header: <span className="sr-only">Thao tác</span>,
      headerClassName: 'text-right',
      className: 'text-right',
      cell: (r) =>
        r.status === 'PENDING' ? (
          <div className="inline-flex items-center gap-1.5">
            <Button size="sm" onClick={() => setApproveTarget(r)}>
              <Check className="h-4 w-4" aria-hidden="true" />
              Duyệt đơn
            </Button>
            <Button
              variant="outline"
              size="sm"
              className="text-destructive"
              onClick={() => {
                setRejectReason('');
                setRejectTarget(r);
              }}
            >
              <X className="h-4 w-4" aria-hidden="true" />
              Từ chối
            </Button>
          </div>
        ) : (
          <span className="text-xs text-muted-foreground">Đã xử lý</span>
        ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Đơn xin nghỉ & Học bù"
        description="Duyệt hoặc từ chối đơn xin nghỉ của học viên trong các lớp bạn phụ trách."
      />

      <div className="flex flex-wrap items-center gap-2">
        {FILTERS.map((f) => (
          <Button
            key={f.label}
            variant={status === f.value ? 'default' : 'outline'}
            size="sm"
            onClick={() => setStatus(f.value)}
          >
            {f.label}
          </Button>
        ))}

        <Button
          variant="outline"
          size="icon"
          className="ml-auto"
          aria-label="Làm mới danh sách đơn"
          onClick={() => void query.refetch()}
        >
          <RefreshCw
            className={`h-4 w-4 ${query.isFetching ? 'animate-spin' : ''}`}
            aria-hidden="true"
          />
        </Button>
      </div>

      {query.isError ? (
        <ErrorState message={query.error.message} onRetry={() => void query.refetch()} />
      ) : (
        <DataTable
          data={query.data ?? []}
          columns={columns}
          rowKey={(r) => r.id}
          loading={query.isLoading}
          stickyFirstCol
          stickyLastCol
          emptyTitle="Không có đơn xin nghỉ nào"
          emptyDescription="Chưa có đơn xin nghỉ nào ở trạng thái đang lọc."
          emptyAction={
            status !== '' ? (
              <Button variant="outline" size="sm" onClick={() => setStatus('')}>
                <CalendarOff className="h-4 w-4" aria-hidden="true" />
                Xem tất cả
              </Button>
            ) : undefined
          }
        />
      )}

      <ConfirmDialog
        open={Boolean(approveTarget)}
        onOpenChange={(open) => !open && setApproveTarget(null)}
        title="Duyệt đơn xin nghỉ"
        description={
          approveTarget
            ? `Duyệt đơn xin nghỉ của ${approveTarget.studentName} cho lớp ${approveTarget.courseName}?${
                approveTarget.makeupLessonId
                  ? ` Học viên đã đăng ký học bù lớp ${approveTarget.makeupCourseName}.`
                  : ''
              }`
            : ''
        }
        confirmLabel="Duyệt đơn"
        loading={busy}
        onConfirm={handleApprove}
      />

      <Dialog open={Boolean(rejectTarget)} onOpenChange={(open) => !open && setRejectTarget(null)}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>Từ chối đơn xin nghỉ</DialogTitle>
            <DialogDescription>
              {rejectTarget
                ? `Nhập lý do từ chối đơn của ${rejectTarget.studentName} để học viên nắm thông tin.`
                : ''}
            </DialogDescription>
          </DialogHeader>
          <form onSubmit={handleReject} className="mt-4 space-y-4">
            <div className="space-y-1.5">
              <Label htmlFor="reject-reason">Lý do từ chối *</Label>
              <Textarea
                id="reject-reason"
                rows={3}
                value={rejectReason}
                onChange={(e) => setRejectReason(e.target.value)}
                placeholder="Ví dụ: Buổi học bù đã đủ sĩ số, vui lòng chọn buổi khác..."
                required
              />
            </div>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setRejectTarget(null)}>
                Hủy
              </Button>
              <Button type="submit" variant="destructive" disabled={busy || !rejectReason.trim()}>
                Xác nhận từ chối
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>
    </div>
  );
}
