import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { CheckCircle2, Clock, Lock, QrCode, Users } from 'lucide-react';
import { QRCodeSVG } from 'qrcode.react';
import { toast } from 'sonner';
import { attendanceApi } from '@/api/endpoints/attendance';
import { queryKeys } from '@/api/query-keys';
import type { AttendanceStatus } from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import { fmtTime } from '@/lib/format';

interface ProjectorAttendanceDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  sessionId: number | null;
  onClosed?: () => void;
}

function formatCountdown(expiresAt?: string): string {
  if (!expiresAt) return '00:00';
  const diff = Math.max(0, Math.floor((new Date(expiresAt).getTime() - Date.now()) / 1000));
  const m = Math.floor(diff / 60);
  const s = diff % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

export function ProjectorAttendanceDialog({
  open,
  onOpenChange,
  sessionId,
  onClosed,
}: ProjectorAttendanceDialogProps) {
  const qc = useQueryClient();
  const [countdown, setCountdown] = React.useState('00:00');
  const [closeOpen, setCloseOpen] = React.useState(false);
  const [closing, setClosing] = React.useState(false);
  const [updatingStudentId, setUpdatingStudentId] = React.useState<number | null>(null);

  const liveQuery = useQuery({
    queryKey: queryKeys.attendanceLive(sessionId ?? 0),
    queryFn: () => attendanceApi.live(sessionId!).then((r) => r.data),
    enabled: open && Boolean(sessionId),
  });

  const live = liveQuery.data;
  const isOpenSession = Boolean(live?.session.open);

  // Poll mỗi 3 giây khi Projector Mode đang mở & phiên đang mở
  React.useEffect(() => {
    if (!open || !sessionId || !isOpenSession) return;
    const pollTimer = window.setInterval(() => {
      void liveQuery.refetch();
    }, 3000);
    return () => {
      window.clearInterval(pollTimer);
    };
  }, [open, sessionId, isOpenSession, liveQuery]);

  // Đồng hồ đếm ngược 1 giây
  React.useEffect(() => {
    if (!open || !live?.session.expiresAt) return;
    setCountdown(formatCountdown(live.session.expiresAt));
    const timer = window.setInterval(() => {
      setCountdown(formatCountdown(live.session.expiresAt));
    }, 1000);
    return () => {
      window.clearInterval(timer);
    };
  }, [open, live?.session.expiresAt]);

  const handleManualStatus = async (studentId: number, status: AttendanceStatus) => {
    if (!sessionId) return;
    setUpdatingStudentId(studentId);
    try {
      await attendanceApi.updateRecord({ sessionId, studentId, status });
      await liveQuery.refetch();
      void qc.invalidateQueries({ queryKey: ['attendance'] });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể cập nhật trạng thái');
    } finally {
      setUpdatingStudentId(null);
    }
  };

  const handleCloseSession = async () => {
    if (!sessionId) return;
    setClosing(true);
    try {
      await attendanceApi.closeSession(sessionId);
      toast.success('Đã đóng phiên điểm danh');
      setCloseOpen(false);
      await liveQuery.refetch();
      void qc.invalidateQueries({ queryKey: ['attendance'] });
      onClosed?.();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể đóng phiên điểm danh');
    } finally {
      setClosing(false);
    }
  };

  return (
    <>
      <Dialog open={open} onOpenChange={onOpenChange}>
        <DialogContent className="max-w-5xl max-h-[90vh] flex flex-col overflow-hidden bg-card">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2 text-xl">
              <QrCode className="h-5 w-5 text-primary" aria-hidden="true" />
              {live ? `Điểm danh lớp ${live.session.courseName}` : 'Chiếu lớp Điểm danh QR/PIN'}
            </DialogTitle>
            <DialogDescription>
              Học viên mở app CeLeHub để quét mã QR (đổi tự động) hoặc nhập mã PIN 6 chữ số.
            </DialogDescription>
          </DialogHeader>

          {liveQuery.isLoading ? (
            <div className="mt-6 grid grid-cols-1 gap-6 lg:grid-cols-2">
              <Skeleton className="h-80 w-full" />
              <Skeleton className="h-80 w-full" />
            </div>
          ) : live ? (
            <div className="mt-4 grid min-h-0 flex-1 grid-cols-1 gap-6 overflow-y-auto lg:grid-cols-12 lg:overflow-hidden">
              {/* Cột trái: QR + PIN cỡ cực đại để chiếu máy chiếu */}
              <div className="lg:col-span-5 flex flex-col items-center justify-between rounded-xl border border-border bg-background p-6 text-center space-y-5">
                <div className="flex items-center gap-2">
                  <StatusBadge
                    status={live.session.open ? 'ACTIVE' : 'CLOSED'}
                    label={live.session.open ? 'Đang mở điểm danh' : 'Đã đóng phiên'}
                  />
                  {live.session.open && (
                    <span className="inline-flex items-center gap-1 rounded-full border border-border bg-card px-2.5 py-0.5 text-xs font-semibold tabular-nums">
                      <Clock className="h-3.5 w-3.5 text-primary" aria-hidden="true" />
                      Còn {countdown}
                    </span>
                  )}
                </div>

                <div className="rounded-xl border-2 border-border bg-white p-4 shadow-xs">
                  <QRCodeSVG
                    value={live.session.qrPayload || live.session.pinCode}
                    size={240}
                    level="M"
                  />
                </div>

                <div className="space-y-1">
                  <div className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                    Mã PIN 6 số
                  </div>
                  <div className="font-heading text-5xl font-extrabold tracking-[0.22em] text-primary tabular-nums">
                    {live.session.pinCode}
                  </div>
                  <p className="text-[11px] text-muted-foreground tabular-nums">
                    Mã QR tự làm mới mỗi {live.session.qrExpiresInSeconds}s · Cập nhật trực tiếp mỗi 3s
                  </p>
                </div>

                {live.session.open && (
                  <Button
                    variant="destructive"
                    className="w-full"
                    onClick={() => setCloseOpen(true)}
                  >
                    <Lock className="h-4 w-4" aria-hidden="true" />
                    Đóng phiên điểm danh
                  </Button>
                )}
              </div>

              {/* Cột phải: Danh sách điểm danh trực tiếp */}
              <div className="lg:col-span-7 flex min-h-0 flex-col rounded-xl border border-border bg-card">
                <div className="flex items-center justify-between border-b border-border px-4 py-3 bg-muted/30">
                  <div className="flex items-center gap-2 font-heading text-sm font-semibold">
                    <Users className="h-4 w-4 text-primary" aria-hidden="true" />
                    <span>Danh sách điểm danh</span>
                  </div>
                  <span className="inline-flex items-center gap-1.5 rounded-full bg-accent px-3 py-1 text-xs font-bold text-accent-foreground tabular-nums">
                    <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
                    {live.presentCount} / {live.total} đã có mặt
                  </span>
                </div>

                <div className="flex-1 min-h-[320px] max-h-[65vh] overflow-y-auto divide-y divide-border">
                  {live.students.map((st) => (
                    <div
                      key={st.studentId}
                      className="flex items-center justify-between gap-3 px-4 py-2.5"
                    >
                      <div className="min-w-0 flex-1">
                        <div className="truncate text-sm font-semibold text-foreground">
                          {st.fullName}
                        </div>
                        <div className="text-xs text-muted-foreground tabular-nums">
                          {st.checkInTime
                            ? `Check-in lúc ${fmtTime(st.checkInTime)} (${st.method ?? 'Thủ công'})`
                            : 'Chưa điểm danh'}
                        </div>
                      </div>

                      <div className="flex items-center gap-2 shrink-0">
                        <div className="hidden xl:inline-flex items-center rounded-md border border-border bg-muted/40 p-0.5">
                          {(
                            [
                              ['PRESENT', 'Có mặt'],
                              ['LATE', 'Muộn'],
                              ['EXCUSED', 'Phép'],
                              ['ABSENT', 'Vắng'],
                            ] as const
                          ).map(([code, label]) => {
                            const active = st.status === code;
                            return (
                              <button
                                key={code}
                                type="button"
                                disabled={updatingStudentId === st.studentId}
                                onClick={() => void handleManualStatus(st.studentId, code)}
                                className={
                                  active
                                    ? 'rounded px-2 py-1 text-[11px] font-semibold bg-primary text-primary-foreground shadow-xs cursor-pointer'
                                    : 'rounded px-2 py-1 text-[11px] font-medium text-muted-foreground hover:text-foreground hover:bg-card cursor-pointer'
                                }
                              >
                                {label}
                              </button>
                            );
                          })}
                        </div>
                        <div className="flex items-center gap-2 xl:hidden">
                          <StatusBadge status={st.status} />
                          <div className="w-32">
                            <Select
                              value={st.status}
                              disabled={updatingStudentId === st.studentId}
                              onValueChange={(v) =>
                                void handleManualStatus(st.studentId, v as AttendanceStatus)
                              }
                            >
                              <SelectTrigger className="h-8 text-xs">
                                <SelectValue />
                              </SelectTrigger>
                              <SelectContent>
                                <SelectItem value="PRESENT">Có mặt</SelectItem>
                                <SelectItem value="LATE">Đi muộn</SelectItem>
                                <SelectItem value="EXCUSED">Có phép</SelectItem>
                                <SelectItem value="ABSENT">Vắng mặt</SelectItem>
                              </SelectContent>
                            </Select>
                          </div>
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          ) : null}
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={closeOpen}
        onOpenChange={setCloseOpen}
        title="Đóng phiên điểm danh"
        description="Học viên chưa check-in sẽ không thể quét QR hoặc nhập PIN sau khi đóng phiên. Vẫn có thể chỉnh tay trạng thái."
        confirmLabel="Đóng phiên"
        variant="destructive"
        loading={closing}
        onConfirm={handleCloseSession}
      />
    </>
  );
}
