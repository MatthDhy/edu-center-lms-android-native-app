import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AlertTriangle,
  CalendarDays,
  ChevronRight,
  GraduationCap,
  Inbox,
  KeyRound,
  Lock,
  Megaphone,
  Plus,
  RefreshCw,
  School,
  Wallet,
} from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { Bar, BarChart, CartesianGrid, Cell, XAxis, YAxis } from 'recharts';
import { coursesApi } from '@/api/endpoints/courses';
import { financeApi } from '@/api/endpoints/finance';
import { leaveApi } from '@/api/endpoints/leave';
import { notificationsApi } from '@/api/endpoints/notifications';
import { usersApi } from '@/api/endpoints/users';
import { queryKeys } from '@/api/query-keys';
import { DateText } from '@/components/shared/DateText';
import { EmptyState } from '@/components/shared/EmptyState';
import { MoneyText } from '@/components/shared/MoneyText';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatCard } from '@/components/shared/StatCard';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import {
  ChartContainer,
  ChartTooltip,
  ChartTooltipContent,
  type ChartConfig,
} from '@/components/ui/chart';
import { Skeleton } from '@/components/ui/skeleton';
import { fmtMoney, fmtTime, toIsoDate } from '@/lib/format';
import { currentMonth, formatShortMonth, shortMoney } from '@/lib/month';
import { UserFormModal } from '../components/UserFormModal';

const chartConfig: ChartConfig = {
  amount: { label: 'Doanh thu', color: '#18181B' },
};

const TARGET_LABELS: Record<string, string> = {
  ALL: 'Toàn trung tâm',
  STUDENTS: 'Học viên',
  TEACHERS: 'Giảng viên',
  COURSE: 'Theo lớp',
};

export function DashboardPage() {
  const navigate = useNavigate();
  const qc = useQueryClient();
  const month = currentMonth();
  const todayIso = toIsoDate(new Date());

  const [createUserModal, setCreateUserModal] = React.useState<{
    open: boolean;
    role: 'STUDENT' | 'TEACHER';
  }>({ open: false, role: 'STUDENT' });

  const statsQuery = useQuery({
    queryKey: queryKeys.userStats,
    queryFn: () => usersApi.stats().then((r) => r.data),
  });

  const usersQuery = useQuery({
    queryKey: queryKeys.users({}),
    queryFn: () => usersApi.list({}).then((r) => r.data),
  });

  const coursesQuery = useQuery({
    queryKey: queryKeys.courses({}),
    queryFn: () => coursesApi.list({}).then((r) => r.data),
  });

  const financeQuery = useQuery({
    queryKey: queryKeys.financeOverview(month),
    queryFn: () => financeApi.overview(month).then((r) => r.data),
  });

  const leaveQuery = useQuery({
    queryKey: queryKeys.adminLeave('PENDING'),
    queryFn: () => leaveApi.adminList('PENDING').then((r) => r.data),
  });

  const todayLessonsQuery = useQuery({
    queryKey: queryKeys.adminTimetable(todayIso, todayIso),
    queryFn: () => coursesApi.timetable(todayIso, todayIso).then((r) => r.data),
  });

  const unmatchedQuery = useQuery({
    queryKey: queryKeys.unmatchedTxns({ status: 'PENDING', page: 0, size: 5 }),
    queryFn: () =>
      financeApi.unmatched({ status: 'PENDING', page: 0, size: 5 }).then((r) => r.data),
  });

  const broadcastsQuery = useQuery({
    queryKey: queryKeys.broadcastLogs(0, 5),
    queryFn: () => notificationsApi.broadcastLogs(0, 5).then((r) => r.data),
  });

  const refreshAll = () => {
    void qc.invalidateQueries({ queryKey: ['admin'] });
  };

  const stats = statsQuery.data;
  const users = usersQuery.data ?? [];
  const courses = coursesQuery.data ?? [];
  const fin = financeQuery.data;
  const todayLessons = todayLessonsQuery.data ?? [];
  const pendingLeaves = leaveQuery.data?.length ?? 0;
  const unmatchedPending = unmatchedQuery.data?.totalElements ?? 0;
  const broadcasts = broadcastsQuery.data?.content ?? [];

  const openCourses = courses.filter((c) => c.status === 'ACTIVE');
  const noLessons = openCourses.filter((c) => c.lessonCount === 0).length;
  const noStudents = openCourses.filter((c) => c.studentCount === 0).length;
  const pendingPwUsers = users.filter((u) => u.mustChangePassword);
  const overdueCount = fin?.overdueCount ?? 0;

  const monthlyData = (fin?.monthly ?? []).map((m) => ({
    rawMonth: m.month,
    label: formatShortMonth(m.month),
    amount: m.amount,
  }));

  const todoItems = [
    {
      label: 'Khoản học phí quá hạn',
      count: overdueCount,
      icon: Wallet,
      to: '/admin/finance',
    },
    {
      label: 'Giao dịch SePay chưa khớp',
      count: unmatchedPending,
      icon: AlertTriangle,
      to: '/admin/finance?tab=unmatched',
    },
    {
      label: 'Đơn xin nghỉ chờ duyệt',
      count: pendingLeaves,
      icon: Inbox,
      to: '/admin/leave',
    },
    {
      label: 'Tài khoản chưa đổi mật khẩu',
      count: pendingPwUsers.length,
      icon: KeyRound,
      to: '/admin/students',
    },
    {
      label: 'Tài khoản đang bị khóa',
      count: stats?.lockedUsers ?? 0,
      icon: Lock,
      to: '/admin/students',
    },
    {
      label: 'Lớp mở chưa có lịch học',
      count: noLessons,
      icon: CalendarDays,
      to: '/admin/courses',
    },
    {
      label: 'Lớp mở chưa có học viên',
      count: noStudents,
      icon: GraduationCap,
      to: '/admin/courses',
    },
  ];

  const recentStudents = users
    .filter((u) => u.role === 'STUDENT')
    .slice(0, 6);

  return (
    <div className="space-y-6">
      <PageHeader
        title="Tổng quan trung tâm"
        description="Theo dõi học viên, lớp học, doanh thu học phí và các đầu việc vận hành cần xử lý."
        actions={
          <>
            <Button
              size="sm"
              onClick={() => setCreateUserModal({ open: true, role: 'STUDENT' })}
            >
              <Plus className="h-4 w-4" aria-hidden="true" />
              Thêm học viên
            </Button>
            <Button
              size="sm"
              variant="outline"
              onClick={() => setCreateUserModal({ open: true, role: 'TEACHER' })}
            >
              <Plus className="h-4 w-4" aria-hidden="true" />
              Thêm giảng viên
            </Button>
            <Button size="sm" variant="outline" onClick={() => navigate('/admin/courses')}>
              <School className="h-4 w-4" aria-hidden="true" />
              Tạo lớp học
            </Button>
            <Button
              size="icon"
              variant="outline"
              aria-label="Làm mới tổng quan"
              onClick={refreshAll}
            >
              <RefreshCw
                className={`h-4 w-4 ${statsQuery.isFetching || financeQuery.isFetching ? 'animate-spin' : ''}`}
                aria-hidden="true"
              />
            </Button>
          </>
        }
      />

      {/* 4 KPI Cards */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          label="Học viên đang học"
          value={stats?.totalStudents ?? 0}
          hint={`${stats?.activeUsers ?? 0} hoạt động / ${stats?.totalUsers ?? 0} tài khoản`}
          icon={GraduationCap}
          loading={statsQuery.isLoading}
        />
        <StatCard
          label="Lớp đang chạy"
          value={openCourses.length}
          hint={`/${courses.length} tổng lớp · ${noLessons} chưa có lịch`}
          icon={School}
          loading={coursesQuery.isLoading}
        />
        <StatCard
          label={`Doanh thu tháng ${month}`}
          value={<MoneyText amount={fin?.revenueMonth} />}
          hint={
            fin
              ? `VietQR ${fmtMoney(fin.revenueMonthVietQr)} · Tiền mặt ${fmtMoney(fin.revenueMonthCash)}`
              : undefined
          }
          icon={Wallet}
          loading={financeQuery.isLoading}
        />
        <StatCard
          label="Công nợ chưa thu"
          value={<MoneyText amount={fin?.outstandingTotal} />}
          hint={
            fin ? `${fin.outstandingCount} khoản · ${fin.overdueCount} quá hạn` : undefined
          }
          icon={AlertTriangle}
          loading={financeQuery.isLoading}
        />
      </div>

      {/* 2-Column Workspace */}
      <div className="grid grid-cols-1 gap-6 xl:grid-cols-12">
        {/* Left column */}
        <div className="space-y-6 xl:col-span-6">
          <Card>
            <CardHeader className="flex flex-row items-center justify-between space-y-0 pb-3">
              <div>
                <CardTitle>Lịch dạy hôm nay</CardTitle>
                <CardDescription>Các ca học trong ngày {todayIso}</CardDescription>
              </div>
              <Link
                to="/admin/timetable"
                className="text-xs font-medium text-foreground underline-offset-4 hover:underline"
              >
                Thời khóa biểu
              </Link>
            </CardHeader>
            <CardContent>
              {todayLessonsQuery.isLoading ? (
                <div className="space-y-2">
                  <Skeleton className="h-12 w-full" />
                  <Skeleton className="h-12 w-full" />
                </div>
              ) : todayLessons.length === 0 ? (
                <EmptyState
                  icon={CalendarDays}
                  title="Hôm nay không có ca học"
                  description="Chưa có buổi học nào được xếp lịch trong ngày hôm nay."
                  className="py-8"
                />
              ) : (
                <div className="divide-y divide-border">
                  {todayLessons.map((l) => (
                    <div
                      key={l.id}
                      className="flex items-center justify-between gap-3 py-3 first:pt-0 last:pb-0"
                    >
                      <div className="min-w-0">
                        <div className="flex items-center gap-2">
                          <span className="text-xs font-bold tabular-nums text-foreground">
                            {fmtTime(l.startTime)}–{fmtTime(l.endTime)}
                          </span>
                          <span className="truncate font-semibold text-sm text-foreground">
                            {l.courseName}
                          </span>
                        </div>
                        <div className="mt-0.5 text-xs text-muted-foreground truncate">
                          {l.teacherName} {l.room ? `· Phòng ${l.room}` : '· Chưa xếp phòng'}
                        </div>
                      </div>
                      <StatusBadge status={l.status} />
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>

          <Card>
            <CardHeader className="flex flex-row items-center justify-between space-y-0 pb-3">
              <div>
                <CardTitle>Học viên mới &amp; trạng thái mật khẩu</CardTitle>
                <CardDescription>
                  {pendingPwUsers.length} tài khoản chưa đổi mật khẩu lần đầu
                </CardDescription>
              </div>
              <Link
                to="/admin/students"
                className="text-xs font-medium text-foreground underline-offset-4 hover:underline"
              >
                Xem tất cả
              </Link>
            </CardHeader>
            <CardContent>
              {usersQuery.isLoading ? (
                <div className="space-y-2">
                  <Skeleton className="h-10 w-full" />
                  <Skeleton className="h-10 w-full" />
                  <Skeleton className="h-10 w-full" />
                </div>
              ) : recentStudents.length === 0 ? (
                <EmptyState
                  icon={GraduationCap}
                  title="Chưa có học viên nào"
                  className="py-8"
                />
              ) : (
                <div className="divide-y divide-border">
                  {recentStudents.map((u) => (
                    <div
                      key={u.id}
                      className="flex items-center justify-between gap-3 py-2.5 first:pt-0 last:pb-0"
                    >
                      <div className="min-w-0">
                        <div className="truncate text-sm font-medium text-foreground">
                          {u.fullName}
                        </div>
                        <div className="truncate text-xs text-muted-foreground">{u.email}</div>
                      </div>
                      <div className="flex items-center gap-1.5 shrink-0">
                        {u.mustChangePassword && (
                          <StatusBadge status="PENDING" label="Chưa đổi MK" tone="warning" />
                        )}
                        <StatusBadge status={u.status} />
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>
        </div>

        {/* Right column */}
        <div className="space-y-6 xl:col-span-6">
          <Card>
            <CardHeader className="flex flex-row items-center justify-between space-y-0 pb-3">
              <div>
                <CardTitle>Doanh thu học phí 12 tháng</CardTitle>
                <CardDescription>
                  Cột đen đậm là tháng hiện tại ({formatShortMonth(fin?.month ?? month)})
                </CardDescription>
              </div>
              <Link
                to="/admin/finance"
                className="text-xs font-medium text-foreground underline-offset-4 hover:underline"
              >
                Chi tiết học phí
              </Link>
            </CardHeader>
            <CardContent>
              {financeQuery.isLoading ? (
                <Skeleton className="h-[240px] w-full" />
              ) : monthlyData.length === 0 ? (
                <EmptyState title="Chưa có dữ liệu doanh thu" className="py-10" />
              ) : (
                <ChartContainer config={chartConfig} className="h-[240px]">
                  <BarChart data={monthlyData} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
                    <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#E4E4E7" />
                    <XAxis
                      dataKey="label"
                      tickLine={false}
                      axisLine={false}
                      tick={{ fill: '#71717A', fontSize: 11 }}
                    />
                    <YAxis
                      tickLine={false}
                      axisLine={false}
                      width={48}
                      tickFormatter={(v) => shortMoney(Number(v))}
                      tick={{ fill: '#71717A', fontSize: 11 }}
                    />
                    <ChartTooltip
                      content={
                        <ChartTooltipContent valueFormatter={(v) => fmtMoney(v)} />
                      }
                    />
                    <Bar dataKey="amount" radius={[4, 4, 0, 0]}>
                      {monthlyData.map((entry) => (
                        <Cell
                          key={entry.rawMonth}
                          fill={entry.rawMonth === fin?.month ? '#18181B' : '#D4D4D8'}
                        />
                      ))}
                    </Bar>
                  </BarChart>
                </ChartContainer>
              )}
            </CardContent>
          </Card>

          <Card>
            <CardHeader className="pb-3">
              <CardTitle>Việc cần xử lý</CardTitle>
              <CardDescription>Tổng hợp cảnh báo tài chính, nghỉ phép và lớp học</CardDescription>
            </CardHeader>
            <CardContent className="divide-y divide-border">
              {todoItems.map((item) => {
                const Icon = item.icon;
                const hasItems = item.count > 0;
                return (
                  <button
                    key={item.label}
                    type="button"
                    onClick={() => navigate(item.to)}
                    className="flex w-full items-center justify-between gap-3 py-2.5 text-left transition-colors hover:bg-muted/50 px-2 -mx-2 rounded-md cursor-pointer"
                  >
                    <span className="flex items-center gap-2.5 text-sm">
                      <Icon className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
                      <span>{item.label}</span>
                    </span>
                    <span className="flex items-center gap-2">
                      <span
                        className={`text-sm font-bold tabular-nums ${
                          hasItems ? 'text-foreground' : 'text-muted-foreground/50'
                        }`}
                      >
                        {String(item.count).padStart(2, '0')}
                      </span>
                      <ChevronRight className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
                    </span>
                  </button>
                );
              })}
            </CardContent>
          </Card>

          <Card>
            <CardHeader className="flex flex-row items-center justify-between space-y-0 pb-3">
              <div>
                <CardTitle>Thông báo đã gửi gần đây</CardTitle>
                <CardDescription>5 lần phát thông báo mới nhất</CardDescription>
              </div>
              <Link
                to="/admin/broadcasts"
                className="text-xs font-medium text-foreground underline-offset-4 hover:underline"
              >
                Gửi thông báo
              </Link>
            </CardHeader>
            <CardContent>
              {broadcastsQuery.isLoading ? (
                <div className="space-y-2">
                  <Skeleton className="h-10 w-full" />
                  <Skeleton className="h-10 w-full" />
                </div>
              ) : broadcasts.length === 0 ? (
                <EmptyState
                  icon={Megaphone}
                  title="Chưa có thông báo nào được gửi"
                  className="py-8"
                />
              ) : (
                <div className="divide-y divide-border">
                  {broadcasts.map((b) => (
                    <div
                      key={b.id}
                      className="flex items-center justify-between gap-3 py-2.5 first:pt-0 last:pb-0"
                    >
                      <div className="min-w-0">
                        <div className="truncate text-sm font-medium text-foreground">
                          {b.title}
                        </div>
                        <div className="text-xs text-muted-foreground">
                          {TARGET_LABELS[b.target] ?? b.target}
                          {b.courseName ? ` · ${b.courseName}` : ''} ·{' '}
                          <span className="tabular-nums">{b.recipientCount}</span> người nhận
                        </div>
                      </div>
                      <DateText
                        value={b.createdAt}
                        mode="datetime"
                        className="text-xs text-muted-foreground shrink-0"
                      />
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>
        </div>
      </div>

      <UserFormModal
        open={createUserModal.open}
        onOpenChange={(open) => setCreateUserModal((prev) => ({ ...prev, open }))}
        defaultRole={createUserModal.role}
        onSaved={() => {
          void qc.invalidateQueries({ queryKey: ['admin', 'users'] });
        }}
      />
    </div>
  );
}
