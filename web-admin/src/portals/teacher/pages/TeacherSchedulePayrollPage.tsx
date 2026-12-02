import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  Banknote,
  CalendarDays,
  ChevronLeft,
  ChevronRight,
  Clock,
  RefreshCw,
} from 'lucide-react';
import { payrollApi } from '@/api/endpoints/payroll';
import { teacherApi } from '@/api/endpoints/teacher';
import { queryKeys } from '@/api/query-keys';
import { DateText } from '@/components/shared/DateText';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { MoneyText } from '@/components/shared/MoneyText';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatCard } from '@/components/shared/StatCard';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Skeleton } from '@/components/ui/skeleton';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { addDays, fmtTime, mondayOf, toIsoDate, WEEKDAYS } from '@/lib/format';
import { currentMonth } from '@/lib/month';

function formatDayMonth(d: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(d.getDate())}/${pad(d.getMonth() + 1)}`;
}

export function TeacherSchedulePayrollPage() {
  const [tab, setTab] = React.useState('schedule');
  const [weekStart, setWeekStart] = React.useState(() => mondayOf(new Date()));
  const [month, setMonth] = React.useState(currentMonth());

  const fromIso = toIsoDate(weekStart);
  const toIso = toIsoDate(addDays(weekStart, 6));

  const lessonsQuery = useQuery({
    queryKey: queryKeys.teacherLessons(fromIso, toIso),
    queryFn: () => teacherApi.myLessons(fromIso, toIso).then((r) => r.data),
    enabled: tab === 'schedule',
  });

  const payrollQuery = useQuery({
    queryKey: queryKeys.teacherPayroll(month),
    queryFn: () => payrollApi.mine(month).then((r) => r.data),
    enabled: tab === 'payroll',
  });

  const days = Array.from({ length: 7 }, (_, i) => addDays(weekStart, i));
  const lessons = lessonsQuery.data ?? [];
  const payroll = payrollQuery.data;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Lịch dạy & Phiếu lương"
        description="Theo dõi lịch giảng dạy hàng tuần và chi tiết phiếu lương hàng tháng."
      />

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList>
          <TabsTrigger value="schedule">
            <CalendarDays className="mr-1.5 h-4 w-4" aria-hidden="true" />
            Lịch dạy tuần
          </TabsTrigger>
          <TabsTrigger value="payroll">
            <Banknote className="mr-1.5 h-4 w-4" aria-hidden="true" />
            Phiếu lương tháng
          </TabsTrigger>
        </TabsList>

        <TabsContent value="schedule" className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-border bg-card p-3">
            <div className="flex flex-wrap items-center gap-2">
              <Button
                variant="outline"
                size="sm"
                onClick={() => setWeekStart((d) => addDays(d, -7))}
              >
                <ChevronLeft className="h-4 w-4" aria-hidden="true" />
                Tuần trước
              </Button>
              <Button
                variant="secondary"
                size="sm"
                onClick={() => setWeekStart(mondayOf(new Date()))}
              >
                Tuần này
              </Button>
              <Button
                variant="outline"
                size="sm"
                onClick={() => setWeekStart((d) => addDays(d, 7))}
              >
                Tuần sau
                <ChevronRight className="h-4 w-4" aria-hidden="true" />
              </Button>
              <span className="ml-2 font-heading text-sm font-bold tabular-nums">
                {formatDayMonth(weekStart)} – {formatDayMonth(addDays(weekStart, 6))}
              </span>
            </div>

            <Button
              variant="outline"
              size="icon"
              aria-label="Làm mới lịch dạy"
              onClick={() => void lessonsQuery.refetch()}
            >
              <RefreshCw
                className={`h-4 w-4 ${lessonsQuery.isFetching ? 'animate-spin' : ''}`}
                aria-hidden="true"
              />
            </Button>
          </div>

          {lessonsQuery.isLoading ? (
            <Skeleton className="h-64 w-full" />
          ) : lessonsQuery.isError ? (
            <ErrorState
              message={lessonsQuery.error.message}
              onRetry={() => void lessonsQuery.refetch()}
            />
          ) : (
            <div className="grid grid-cols-1 gap-3 md:grid-cols-7">
              {days.map((d, idx) => {
                const iso = toIsoDate(d);
                const isToday = iso === toIsoDate(new Date());
                const dayLessons = lessons
                  .filter((l) => l.startTime.slice(0, 10) === iso)
                  .sort((a, b) => a.startTime.localeCompare(b.startTime));
                return (
                  <Card
                    key={iso}
                    className={isToday ? 'border-primary ring-1 ring-primary/30' : undefined}
                  >
                    <CardHeader className="p-3 pb-2 border-b border-border">
                      <div className="text-[11px] font-semibold uppercase text-muted-foreground">
                        {WEEKDAYS[idx]}
                      </div>
                      <div className="font-heading text-sm font-bold tabular-nums">
                        {formatDayMonth(d)}
                      </div>
                    </CardHeader>
                    <CardContent className="p-2.5 space-y-2">
                      {dayLessons.length === 0 ? (
                        <p className="py-4 text-center text-[11px] text-muted-foreground">
                          Trống lịch
                        </p>
                      ) : (
                        dayLessons.map((l) => (
                          <div
                            key={l.id}
                            className={`rounded-md border border-border bg-background/70 p-2 text-xs space-y-1 ${
                              l.status === 'CANCELED' ? 'opacity-50 line-through' : ''
                            }`}
                          >
                            <div className="font-bold text-primary tabular-nums">
                              {fmtTime(l.startTime)}–{fmtTime(l.endTime)}
                            </div>
                            <div className="font-semibold text-foreground">{l.courseName}</div>
                            <div className="text-[11px] text-muted-foreground">
                              {l.room || 'Chưa xếp phòng'}
                            </div>
                          </div>
                        ))
                      )}
                    </CardContent>
                  </Card>
                );
              })}
            </div>
          )}
        </TabsContent>

        <TabsContent value="payroll" className="space-y-6">
          <div className="flex flex-wrap items-center gap-3">
            <Label htmlFor="teacher-payroll-month">Chọn tháng</Label>
            <Input
              id="teacher-payroll-month"
              type="month"
              value={month}
              onChange={(e) => e.target.value && setMonth(e.target.value)}
              className="w-44"
            />
            <Button
              variant="outline"
              size="icon"
              aria-label="Làm mới phiếu lương"
              onClick={() => void payrollQuery.refetch()}
            >
              <RefreshCw
                className={`h-4 w-4 ${payrollQuery.isFetching ? 'animate-spin' : ''}`}
                aria-hidden="true"
              />
            </Button>
          </div>

          {payrollQuery.isLoading ? (
            <Skeleton className="h-48 w-full" />
          ) : payrollQuery.isError ? (
            <ErrorState
              message={payrollQuery.error.message}
              onRetry={() => void payrollQuery.refetch()}
            />
          ) : payroll ? (
            <>
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
                <StatCard
                  label={`Thực nhận tháng ${payroll.month}`}
                  value={<MoneyText amount={payroll.total} />}
                  icon={Banknote}
                />
                <StatCard
                  label="Tổng giờ dạy"
                  value={`${Math.round(payroll.hours * 10) / 10} giờ`}
                  icon={Clock}
                />
                <StatCard
                  label="Trạng thái kỳ lương"
                  value={<StatusBadge status={payroll.status} />}
                  hint={
                    payroll.status === 'NOT_READY'
                      ? 'Admin chưa duyệt bảng lương tháng này'
                      : 'Bảng lương đã được duyệt'
                  }
                />
              </div>

              {payroll.status === 'NOT_READY' || payroll.items.length === 0 ? (
                <EmptyState
                  icon={Banknote}
                  title={`Phiếu lương tháng ${payroll.month} chưa sẵn sàng`}
                  description="Bảng lương chỉ hiển thị chi tiết từng ca dạy sau khi Quản trị viên hoàn tất tính lương và bấm Duyệt."
                />
              ) : (
                <Card>
                  <CardHeader>
                    <CardTitle>Chi tiết các ca dạy được tính lương</CardTitle>
                    <CardDescription>
                      Chỉ tính các buổi đã kết thúc, không hủy và có mở phiên điểm danh.
                    </CardDescription>
                  </CardHeader>
                  <CardContent className="p-0">
                    <Table>
                      <TableHeader>
                        <TableRow>
                          <TableHead>Ngày dạy</TableHead>
                          <TableHead>Buổi dạy</TableHead>
                          <TableHead className="text-right">Số giờ</TableHead>
                          <TableHead className="text-right">Đơn giá</TableHead>
                          <TableHead className="text-right">Thành tiền</TableHead>
                        </TableRow>
                      </TableHeader>
                      <TableBody>
                        {payroll.items.map((item) => (
                          <TableRow key={item.id}>
                            <TableCell>
                              <DateText value={item.workDate} />
                            </TableCell>
                            <TableCell>{item.description}</TableCell>
                            <TableCell className="text-right tabular-nums">{item.hours}</TableCell>
                            <TableCell className="text-right">
                              <MoneyText amount={item.rate} />
                            </TableCell>
                            <TableCell className="text-right font-semibold text-primary">
                              <MoneyText amount={item.amount} />
                            </TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  </CardContent>
                </Card>
              )}
            </>
          ) : null}
        </TabsContent>
      </Tabs>
    </div>
  );
}
