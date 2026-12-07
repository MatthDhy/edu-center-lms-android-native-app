import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import { AlertTriangle, CalendarCheck, RefreshCw, UserCheck, Users } from 'lucide-react';
import { attendanceApi } from '@/api/endpoints/attendance';
import { coursesApi } from '@/api/endpoints/courses';
import { queryKeys } from '@/api/query-keys';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatCard } from '@/components/shared/StatCard';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import { fmtDate, fmtTime } from '@/lib/format';

export function AttendancePage() {
  const [courseId, setCourseId] = React.useState('');
  const [from, setFrom] = React.useState('');
  const [to, setTo] = React.useState('');

  const coursesQuery = useQuery({
    queryKey: queryKeys.courses({}),
    queryFn: () => coursesApi.list({}).then((r) => r.data),
  });

  const courses = coursesQuery.data ?? [];

  React.useEffect(() => {
    if (coursesQuery.isLoading) return;
    if (courses.length === 0) {
      if (courseId) setCourseId('');
      return;
    }
    if (!courseId || !courses.some((c) => String(c.id) === courseId)) {
      setCourseId(String(courses[0].id));
    }
  }, [coursesQuery.isLoading, courses, courseId]);

  const matrixQuery = useQuery({
    queryKey: queryKeys.adminAttendance(courseId || 0, from || undefined, to || undefined),
    queryFn: () =>
      attendanceApi
        .matrix(Number(courseId), from || undefined, to || undefined)
        .then((r) => r.data),
    enabled: Boolean(courseId),
  });

  const data = matrixQuery.data;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Chuyên cần & Điểm danh"
        description="Ma trận điểm danh học viên theo lớp (chế độ chỉ đọc — cảnh báo học viên vắng > 20%)."
      />

      <div className="flex flex-wrap items-end gap-3 rounded-lg border border-border bg-card p-4">
        <div className="w-full sm:w-72 space-y-1.5">
          <Label>Lớp học</Label>
          <Select value={courseId} onValueChange={setCourseId}>
            <SelectTrigger>
              <SelectValue placeholder="Chọn lớp học" />
            </SelectTrigger>
            <SelectContent>
              {courses.map((c) => (
                <SelectItem key={c.id} value={String(c.id)}>
                  {c.courseName} — {c.teacherName}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>

        <div className="space-y-1.5">
          <Label htmlFor="att-from">Từ ngày</Label>
          <Input
            id="att-from"
            type="date"
            value={from}
            onChange={(e) => setFrom(e.target.value)}
            className="w-40"
          />
        </div>

        <div className="space-y-1.5">
          <Label htmlFor="att-to">Đến ngày</Label>
          <Input
            id="att-to"
            type="date"
            value={to}
            onChange={(e) => setTo(e.target.value)}
            className="w-40"
          />
        </div>

        <Button
          variant="outline"
          size="icon"
          aria-label="Làm mới bảng chuyên cần"
          onClick={() => void matrixQuery.refetch()}
        >
          <RefreshCw
            className={`h-4 w-4 ${matrixQuery.isFetching ? 'animate-spin' : ''}`}
            aria-hidden="true"
          />
        </Button>
      </div>

      {matrixQuery.isLoading ? (
        <Skeleton className="h-64 w-full" />
      ) : matrixQuery.isError ? (
        <ErrorState message={matrixQuery.error.message} onRetry={() => void matrixQuery.refetch()} />
      ) : data ? (
        <>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <StatCard
              label="Buổi đã điểm danh"
              value={data.sessions.length}
              icon={CalendarCheck}
            />
            <StatCard
              label="Chuyên cần trung bình"
              value={`${data.avgAttendanceRate}%`}
              icon={UserCheck}
            />
            <StatCard
              label="Học viên vắng > 20%"
              value={data.warningCount}
              hint={`trên ${data.students.length} học viên`}
              icon={AlertTriangle}
            />
          </div>

          {data.sessions.length === 0 ? (
            <EmptyState
              icon={Users}
              title="Lớp chưa có phiên điểm danh nào"
              description="Giảng viên mở phiên điểm danh QR/PIN trên Cổng Giảng viên hoặc ứng dụng Android."
            />
          ) : (
            <div className="overflow-x-auto rounded-lg border border-border bg-card">
              <table className="w-full border-collapse text-sm">
                <thead>
                  <tr className="border-b border-border bg-muted/40">
                    <th className="sticky left-0 z-10 min-w-[210px] border-r border-border bg-card px-4 py-3 text-left text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                      Học viên
                    </th>
                    {data.sessions.map((s) => (
                      <th
                        key={s.id}
                        className="min-w-[82px] px-2 py-2.5 text-center text-xs font-semibold"
                      >
                        <div className="tabular-nums">{fmtDate(s.startTime).slice(0, 5)}</div>
                        <div className="text-[10px] font-normal text-muted-foreground tabular-nums">
                          {fmtTime(s.startTime)}
                        </div>
                      </th>
                    ))}
                    <th className="px-4 py-3 text-center text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                      Tỷ lệ vắng
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border">
                  {data.students.map((st) => (
                    <tr
                      key={st.studentId}
                      className={st.warning ? 'bg-[#FEF3F2]/60' : undefined}
                    >
                      <td
                        className={`sticky left-0 z-10 border-r border-border px-4 py-2.5 font-medium ${
                          st.warning ? 'bg-[#FEF3F2] text-[#B42318]' : 'bg-card text-foreground'
                        }`}
                      >
                        <div className="flex items-center gap-1.5">
                          <span className="truncate">{st.fullName}</span>
                          {st.warning && (
                            <AlertTriangle
                              className="h-3.5 w-3.5 shrink-0 text-[#B42318]"
                              aria-label="Vắng quá 20%"
                            />
                          )}
                        </div>
                      </td>
                      {st.cells.map((cell, idx) => (
                        <td key={idx} className="px-2 py-2 text-center">
                          <StatusBadge status={cell} />
                        </td>
                      ))}
                      <td
                        className={`px-4 py-2 text-center font-bold tabular-nums whitespace-nowrap ${
                          st.warning ? 'text-[#B42318]' : 'text-foreground'
                        }`}
                      >
                        {st.absent}/{data.sessions.length} ({st.absentRate}%)
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      ) : null}
    </div>
  );
}
