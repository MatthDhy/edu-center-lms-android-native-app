import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import { Bell, KeyRound, LogOut, Menu, Pause, Play, X } from 'lucide-react';
import { Outlet, useNavigate } from 'react-router-dom';
import { coursesApi } from '@/api/endpoints/courses';
import { financeApi } from '@/api/endpoints/finance';
import { leaveApi } from '@/api/endpoints/leave';
import { queryKeys } from '@/api/query-keys';
import { useAuth } from '@/auth/AuthProvider';
import { Avatar, AvatarFallback, AvatarImage } from '@/components/ui/avatar';
import { Button } from '@/components/ui/button';
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { Sheet, SheetContent, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { cn } from '@/lib/cn';
import { formatVietnameseToday, getGreetingByHour, toIsoDate } from '@/lib/format';
import { currentMonth } from '@/lib/month';
import { AdminSidebar } from './AdminSidebar';

export function AdminLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = React.useState(false);
  const [tabletExpanded, setTabletExpanded] = React.useState(false);
  const [bannerHidden, setBannerHidden] = React.useState(false);
  const [bannerPaused, setBannerPaused] = React.useState(false);

  React.useEffect(() => {
    document.documentElement.dataset.portal = 'admin';
  }, []);

  const month = currentMonth();
  const todayIso = toIsoDate(new Date());

  const financeQuery = useQuery({
    queryKey: queryKeys.financeOverview(month),
    queryFn: () => financeApi.overview(month).then((r) => r.data),
    staleTime: 60_000,
    retry: false,
  });

  const leaveQuery = useQuery({
    queryKey: queryKeys.adminLeave('PENDING'),
    queryFn: () => leaveApi.adminList('PENDING').then((r) => r.data),
    staleTime: 60_000,
    retry: false,
  });

  const lessonsQuery = useQuery({
    queryKey: queryKeys.adminTimetable(todayIso, todayIso),
    queryFn: () => coursesApi.timetable(todayIso, todayIso).then((r) => r.data),
    staleTime: 60_000,
    retry: false,
  });

  const unmatchedQuery = useQuery({
    queryKey: queryKeys.unmatchedTxns({ status: 'PENDING', page: 0, size: 1 }),
    queryFn: () =>
      financeApi.unmatched({ status: 'PENDING', page: 0, size: 1 }).then((r) => r.data),
    staleTime: 60_000,
    retry: false,
  });

  const overdueCount = financeQuery.data?.overdueCount ?? 0;
  const unmatchedCount = unmatchedQuery.data?.totalElements ?? 0;
  const pendingLeaves = leaveQuery.data?.length ?? 0;
  const todayLessonsCount = lessonsQuery.data?.length ?? 0;
  const totalAlerts = overdueCount + unmatchedCount + pendingLeaves;

  const operationalAlerts = React.useMemo(() => {
    const items: Array<{ label: string; to: string }> = [];
    if (overdueCount > 0) {
      items.push({ label: `Có ${overdueCount} khoản học phí quá hạn`, to: '/admin/finance' });
    }
    if (unmatchedCount > 0) {
      items.push({
        label: `Có ${unmatchedCount} giao dịch SePay chưa khớp`,
        to: '/admin/finance?tab=unmatched',
      });
    }
    if (pendingLeaves > 0) {
      items.push({ label: `Có ${pendingLeaves} đơn xin nghỉ chờ duyệt`, to: '/admin/leave' });
    }
    if (todayLessonsCount > 0) {
      items.push({
        label: `${todayLessonsCount} buổi học diễn ra hôm nay`,
        to: '/admin/timetable',
      });
    }
    return items;
  }, [overdueCount, unmatchedCount, pendingLeaves, todayLessonsCount]);

  const initials = (user?.fullName ?? 'AD')
    .split(' ')
    .filter(Boolean)
    .slice(-2)
    .map((s) => s[0]?.toUpperCase() ?? '')
    .join('');

  return (
    <div className="min-h-screen bg-background text-foreground flex">
      {/* Desktop sidebar (248px) */}
      <aside className="hidden xl:block w-[248px] shrink-0 border-r border-border sticky top-0 h-screen">
        <AdminSidebar collapsed={false} />
      </aside>

      {/* Tablet & compact laptop sidebar (64px icon rail or expanded) */}
      <aside
        className={cn(
          'hidden md:block xl:hidden shrink-0 border-r border-border sticky top-0 h-screen transition-[width] duration-200',
          tabletExpanded ? 'w-[248px]' : 'w-16'
        )}
      >
        <AdminSidebar
          collapsed={!tabletExpanded}
          onToggleCollapse={() => setTabletExpanded((v) => !v)}
        />
      </aside>

      {/* Mobile drawer */}
      <Sheet open={mobileOpen} onOpenChange={setMobileOpen}>
        <SheetContent side="left" className="w-[260px] p-0">
          <SheetHeader className="sr-only">
            <SheetTitle>Menu Quản trị</SheetTitle>
          </SheetHeader>
          <AdminSidebar
            collapsed={false}
            mobile
            onNavigate={() => setMobileOpen(false)}
          />
        </SheetContent>
      </Sheet>

      <div className="flex min-w-0 flex-1 flex-col">
        {/* Announcement bar (real operational alerts only) */}
        {!bannerHidden && operationalAlerts.length > 0 && (
          <div className="flex h-8 items-center justify-between gap-2 border-b border-border bg-primary px-3 text-xs text-primary-foreground">
            <div className="min-w-0 flex-1 overflow-hidden">
              <div
                className="animate-marquee gap-8"
                data-paused={bannerPaused ? 'true' : 'false'}
              >
                {[...operationalAlerts, ...operationalAlerts].map((item, idx) => (
                  <button
                    key={`${item.to}-${idx}`}
                    type="button"
                    onClick={() => navigate(item.to)}
                    className="inline-flex items-center gap-2 hover:underline focus-visible:outline-none focus-visible:underline cursor-pointer"
                  >
                    <span className="h-1.5 w-1.5 rounded-full bg-primary-foreground/70" />
                    <span>{item.label}</span>
                  </button>
                ))}
              </div>
            </div>
            <div className="flex shrink-0 items-center gap-1">
              <button
                type="button"
                aria-label={bannerPaused ? 'Tiếp tục chạy thông báo' : 'Tạm dừng thông báo'}
                onClick={() => setBannerPaused((v) => !v)}
                className="inline-flex h-6 w-6 items-center justify-center rounded hover:bg-primary-foreground/15 focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-primary-foreground cursor-pointer"
              >
                {bannerPaused ? (
                  <Play className="h-3.5 w-3.5" aria-hidden="true" />
                ) : (
                  <Pause className="h-3.5 w-3.5" aria-hidden="true" />
                )}
              </button>
              <button
                type="button"
                aria-label="Ẩn thanh thông báo"
                onClick={() => setBannerHidden(true)}
                className="inline-flex h-6 w-6 items-center justify-center rounded hover:bg-primary-foreground/15 focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-primary-foreground cursor-pointer"
              >
                <X className="h-3.5 w-3.5" aria-hidden="true" />
              </button>
            </div>
          </div>
        )}

        {/* Header */}
        <header className="sticky top-0 z-30 flex h-16 items-center justify-between gap-4 border-b border-border bg-card px-4 sm:px-6">
          <div className="flex items-center gap-3 min-w-0">
            <Button
              variant="outline"
              size="icon"
              className="md:hidden shrink-0"
              aria-label="Mở menu điều hướng"
              onClick={() => setMobileOpen(true)}
            >
              <Menu className="h-4 w-4" aria-hidden="true" />
            </Button>

            <div className="min-w-0">
              <div className="truncate text-sm font-semibold text-foreground">
                {getGreetingByHour()}, {user?.fullName ?? 'Quản trị viên'}
              </div>
              <div className="text-xs text-muted-foreground">{formatVietnameseToday()}</div>
            </div>
          </div>

          <div className="flex items-center gap-2">
            {/* Real operational alerts popover */}
            <Popover>
              <PopoverTrigger
                aria-label="Cảnh báo vận hành"
                className="relative inline-flex h-9 w-9 items-center justify-center rounded-md border border-border bg-card text-foreground hover:bg-accent focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
              >
                <Bell className="h-4 w-4" aria-hidden="true" />
                {totalAlerts > 0 && (
                  <span className="absolute -right-1 -top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-destructive px-1 text-[10px] font-bold text-destructive-foreground tabular-nums">
                    {totalAlerts > 99 ? '99+' : totalAlerts}
                  </span>
                )}
              </PopoverTrigger>
              <PopoverContent align="end" className="w-80 p-3">
                <div className="mb-2 flex items-center justify-between">
                  <span className="font-heading text-sm font-semibold">Cảnh báo vận hành</span>
                  <span className="text-xs text-muted-foreground tabular-nums">
                    {operationalAlerts.length} mục
                  </span>
                </div>
                {operationalAlerts.length === 0 ? (
                  <p className="py-4 text-center text-xs text-muted-foreground">
                    Hiện chưa có cảnh báo cần xử lý.
                  </p>
                ) : (
                  <div className="space-y-1.5">
                    {operationalAlerts.map((item) => (
                      <button
                        key={item.to}
                        type="button"
                        onClick={() => navigate(item.to)}
                        className="flex w-full items-center justify-between rounded-md border border-border px-3 py-2 text-left text-xs font-medium hover:bg-accent cursor-pointer"
                      >
                        <span>{item.label}</span>
                      </button>
                    ))}
                  </div>
                )}
              </PopoverContent>
            </Popover>

            <DropdownMenu>
              <DropdownMenuTrigger
                aria-label="Tài khoản quản trị"
                title={user?.fullName ?? undefined}
                className="inline-flex items-center gap-2 rounded-md border border-border bg-card px-2 py-1 hover:bg-accent focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
              >
                <Avatar className="h-7 w-7">
                  <AvatarImage src={user?.avatarUrl ?? undefined} alt={user?.fullName ?? ''} />
                  <AvatarFallback>{initials}</AvatarFallback>
                </Avatar>
                <span className="hidden sm:inline text-xs font-medium max-w-[140px] truncate">
                  {user?.fullName}
                </span>
              </DropdownMenuTrigger>
              <DropdownMenuContent align="end">
                <DropdownMenuLabel>{user?.email}</DropdownMenuLabel>
                <DropdownMenuSeparator />
                <DropdownMenuItem onClick={() => navigate('/change-password')}>
                  <KeyRound className="h-4 w-4" aria-hidden="true" />
                  Đổi mật khẩu
                </DropdownMenuItem>
                <DropdownMenuItem
                  className="text-destructive"
                  onClick={() =>
                    void logout().then(() => {
                      navigate('/login', { replace: true });
                    })
                  }
                >
                  <LogOut className="h-4 w-4" aria-hidden="true" />
                  Đăng xuất
                </DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>
          </div>
        </header>

        {/* Main Workspace */}
        <main className="flex-1 p-4 sm:p-6 lg:p-8">
          <div className="mx-auto w-full max-w-[1600px]">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
}
