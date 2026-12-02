import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import { ArrowRight, CalendarClock, RefreshCw } from 'lucide-react';
import { leaveApi } from '@/api/endpoints/leave';
import { queryKeys } from '@/api/query-keys';
import type { LeaveDto, LeaveStatus } from '@/api/types';
import { DataTable, type DataColumn } from '@/components/shared/DataTable';
import { DateText } from '@/components/shared/DateText';
import { ErrorState } from '@/components/shared/ErrorState';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { fmtDateTime, fmtTime } from '@/lib/format';

const FILTERS: Array<{ value: '' | LeaveStatus; label: string }> = [
  { value: '', label: 'Tất cả' },
  { value: 'PENDING', label: 'Chờ duyệt' },
  { value: 'APPROVED', label: 'Đã duyệt' },
  { value: 'REJECTED', label: 'Từ chối' },
];

export function LeavePage() {
  const [status, setStatus] = React.useState<'' | LeaveStatus>('');

  const query = useQuery({
    queryKey: queryKeys.adminLeave(status || undefined),
    queryFn: () => leaveApi.adminList(status || undefined).then((r) => r.data),
  });

  const columns: DataColumn<LeaveDto>[] = [
    {
      key: 'student',
      header: 'Học viên',
      cell: (r) => <span className="font-semibold text-foreground">{r.studentName}</span>,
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
            <div className="inline-flex items-center gap-1 font-medium">
              <ArrowRight className="h-3.5 w-3.5 text-muted-foreground" aria-hidden="true" />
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
          <p className="line-clamp-2 text-sm text-foreground" title={r.reason}>
            {r.reason}
          </p>
          {r.rejectReason && (
            <p className="text-xs text-[#B42318]">Lý do từ chối: {r.rejectReason}</p>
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
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Đơn xin nghỉ & Học bù"
        description="Theo dõi đơn xin nghỉ toàn trung tâm (chỉ đọc — Giảng viên duyệt trực tiếp ở Cổng Giảng viên hoặc Android)."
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
          emptyTitle="Không có đơn xin nghỉ nào"
          emptyDescription="Chưa có học viên nào gửi đơn xin nghỉ ở trạng thái đang lọc."
          emptyAction={
            status !== '' ? (
              <Button variant="outline" size="sm" onClick={() => setStatus('')}>
                <CalendarClock className="h-4 w-4" aria-hidden="true" />
                Xem tất cả đơn
              </Button>
            ) : undefined
          }
        />
      )}
    </div>
  );
}
