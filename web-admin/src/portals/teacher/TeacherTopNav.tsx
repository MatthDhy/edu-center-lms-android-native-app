import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Bell,
  CheckCheck,
  GraduationCap,
  KeyRound,
  LogOut,
  Menu,
  Plus,
} from 'lucide-react';
import { NavLink, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { notificationsApi } from '@/api/endpoints/notifications';
import { queryKeys } from '@/api/query-keys';
import { useAuth } from '@/auth/AuthProvider';
import { Avatar, AvatarFallback, AvatarImage } from '@/components/ui/avatar';
import { StatusBadge } from '@/components/shared/StatusBadge';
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
import { fmtDateTime } from '@/lib/format';
import { TEACHER_NAV_ITEMS } from './nav';

export function TeacherTopNav() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const qc = useQueryClient();
  const [mobileOpen, setMobileOpen] = React.useState(false);

  const unreadQuery = useQuery({
    queryKey: queryKeys.notificationsUnreadCount,
    queryFn: () => notificationsApi.unreadCount().then((r) => r.data.count),
    staleTime: 60_000,
    retry: false,
  });

  const notifListQuery = useQuery({
    queryKey: queryKeys.notifications,
    queryFn: () =>
      notificationsApi.mine(0, 10).then((r) => (Array.isArray(r.data) ? r.data : r.data.content ?? [])),
    staleTime: 60_000,
    retry: false,
  });

  const handleMarkRead = async (id: number, alreadyRead: boolean) => {
    if (alreadyRead) return;
    try {
      await notificationsApi.markRead(id);
      void qc.invalidateQueries({ queryKey: queryKeys.notifications });
      void qc.invalidateQueries({ queryKey: queryKeys.notificationsUnreadCount });
    } catch {
      // Bỏ qua lỗi mạng nhẹ
    }
  };

  const handleMarkAllRead = async () => {
    try {
      await notificationsApi.markAllRead();
      toast.success('Đã đánh dấu tất cả thông báo là đã đọc');
      void qc.invalidateQueries({ queryKey: queryKeys.notifications });
      void qc.invalidateQueries({ queryKey: queryKeys.notificationsUnreadCount });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể đánh dấu đã đọc');
    }
  };

  const unreadCount = unreadQuery.data ?? 0;

  const initials = (user?.fullName ?? 'GV')
    .split(' ')
    .filter(Boolean)
    .slice(-2)
    .map((s) => s[0]?.toUpperCase() ?? '')
    .join('');

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <header className="sticky top-0 z-30 overflow-x-clip border-b border-border bg-card/95 backdrop-blur-sm">
      <div className="mx-auto flex h-16 max-w-[1440px] items-center justify-between gap-2 px-4 sm:px-6 lg:px-8">
        {/* Left: Hamburger (mobile/tablet/small laptop) + Brand + Teacher pill */}
        <div className="flex items-center gap-2.5 shrink-0">
          <Button
            variant="outline"
            size="icon"
            className="xl:hidden"
            aria-label="Mở menu giảng viên"
            onClick={() => setMobileOpen(true)}
          >
            <Menu className="h-4 w-4" aria-hidden="true" />
          </Button>

          <button
            type="button"
            onClick={() => navigate('/teacher')}
            className="flex items-center gap-2 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring rounded-md cursor-pointer"
          >
            <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-primary text-primary-foreground">
              <GraduationCap className="h-4 w-4" aria-hidden="true" />
            </div>
            <span className="font-heading text-base font-bold tracking-tight">CeLeHub</span>
          </button>

          <span className="hidden 2xl:inline-flex items-center rounded-full bg-accent px-2.5 py-0.5 text-xs font-semibold text-accent-foreground whitespace-nowrap">
            Cổng Giảng viên
          </span>
        </div>

        {/* Center: 6 horizontal nav links (desktop >= 1280px) */}
        <nav aria-label="Điều hướng Giảng viên" className="hidden xl:flex items-center gap-0.5 2xl:gap-1 min-w-0">
          {TEACHER_NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.end}
                className={({ isActive }) =>
                  cn(
                    'inline-flex items-center gap-1.5 rounded-full px-2.5 2xl:px-3 py-1.5 text-[13px] 2xl:text-sm font-medium whitespace-nowrap transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring',
                    isActive
                      ? 'bg-accent text-accent-foreground font-semibold'
                      : 'text-muted-foreground hover:bg-muted hover:text-foreground'
                  )
                }
              >
                <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                <span>{item.label}</span>
              </NavLink>
            );
          })}
        </nav>

        {/* Right: Quick Create Quiz + Notifications + Account */}
        <div className="flex items-center gap-2 shrink-0">
          <Button
            size="sm"
            onClick={() => navigate('/teacher/quizzes')}
            className="hidden sm:inline-flex whitespace-nowrap"
          >
            <Plus className="h-4 w-4" aria-hidden="true" />
            Tạo Quiz
          </Button>

          <Popover>
            <PopoverTrigger
              aria-label="Thông báo cá nhân"
              className="relative inline-flex h-9 w-9 items-center justify-center rounded-md border border-border bg-card text-foreground hover:bg-muted focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
            >
              <Bell className="h-4 w-4" aria-hidden="true" />
              {unreadCount > 0 && (
                <span className="absolute -right-1 -top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-primary px-1 text-[10px] font-bold text-primary-foreground tabular-nums">
                  {unreadCount > 99 ? '99+' : unreadCount}
                </span>
              )}
            </PopoverTrigger>
            <PopoverContent align="end" className="w-80 p-3">
              <div className="mb-2 flex items-center justify-between gap-2">
                <span className="font-heading text-sm font-semibold">Thông báo của bạn</span>
                <div className="flex items-center gap-2">
                  <span className="text-xs text-muted-foreground tabular-nums">
                    {unreadCount} chưa đọc
                  </span>
                  {unreadCount > 0 && (
                    <button
                      type="button"
                      onClick={() => void handleMarkAllRead()}
                      title="Đánh dấu tất cả đã đọc"
                      className="inline-flex items-center gap-1 rounded px-1.5 py-0.5 text-[11px] font-medium text-primary hover:bg-accent cursor-pointer"
                    >
                      <CheckCheck className="h-3.5 w-3.5" aria-hidden="true" />
                      Đọc hết
                    </button>
                  )}
                </div>
              </div>
              {!notifListQuery.data || notifListQuery.data.length === 0 ? (
                <p className="py-4 text-center text-xs text-muted-foreground">
                  Chưa có thông báo mới.
                </p>
              ) : (
                <div className="max-h-80 space-y-2 overflow-y-auto pr-0.5">
                  {notifListQuery.data.map((n) => (
                    <button
                      key={n.id}
                      type="button"
                      onClick={() => void handleMarkRead(n.id, n.read)}
                      className={cn(
                        'w-full rounded-md border p-2.5 text-left text-xs space-y-1 transition-colors hover:bg-muted/60 cursor-pointer',
                        n.read
                          ? 'border-border bg-background/60'
                          : 'border-primary/30 bg-primary/5'
                      )}
                    >
                      <div className="flex items-start justify-between gap-2">
                        <div className={cn('text-foreground', n.read ? 'font-medium' : 'font-semibold')}>
                          {n.title}
                        </div>
                        {(n.priority === 'URGENT' || n.priority === 'WARNING') && (
                          <StatusBadge status={n.priority} className="h-4 px-1.5 text-[10px]" />
                        )}
                      </div>
                      <p className="line-clamp-2 text-muted-foreground">{n.content}</p>
                      <div className="flex items-center justify-between text-[11px] text-muted-foreground">
                        <span>{fmtDateTime(n.createdAt)}</span>
                        {!n.read && <span className="font-medium text-primary">Chưa đọc</span>}
                      </div>
                    </button>
                  ))}
                </div>
              )}
            </PopoverContent>
          </Popover>

          <DropdownMenu>
            <DropdownMenuTrigger
              aria-label="Tài khoản giảng viên"
              title={user?.fullName ?? undefined}
              className="inline-flex items-center gap-2 rounded-full border border-border bg-card p-1 2xl:pl-1 2xl:pr-3 hover:bg-muted focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
            >
              <Avatar className="h-7 w-7">
                <AvatarImage src={user?.avatarUrl ?? undefined} alt={user?.fullName ?? ''} />
                <AvatarFallback>{initials}</AvatarFallback>
              </Avatar>
              <span className="hidden 2xl:inline text-xs font-medium whitespace-nowrap">
                {user?.fullName}
              </span>
            </DropdownMenuTrigger>
            <DropdownMenuContent align="end">
              <DropdownMenuLabel>
                <div className="text-foreground">{user?.fullName}</div>
                <div className="font-normal text-muted-foreground">{user?.email}</div>
              </DropdownMenuLabel>
              <DropdownMenuSeparator />
              <DropdownMenuItem onClick={() => navigate('/change-password')}>
                <KeyRound className="h-4 w-4" aria-hidden="true" />
                Đổi mật khẩu
              </DropdownMenuItem>
              <DropdownMenuItem className="text-destructive" onClick={() => void handleLogout()}>
                <LogOut className="h-4 w-4" aria-hidden="true" />
                Đăng xuất
              </DropdownMenuItem>
            </DropdownMenuContent>
          </DropdownMenu>
        </div>
      </div>

      {/* Mobile/Tablet drawer */}
      <Sheet open={mobileOpen} onOpenChange={setMobileOpen}>
        <SheetContent side="left" className="w-[270px] p-4">
          <SheetHeader className="pb-4 border-b border-border">
            <SheetTitle className="flex items-center gap-2">
              <span className="inline-flex h-7 w-7 items-center justify-center rounded-md bg-primary text-primary-foreground">
                <GraduationCap className="h-4 w-4" aria-hidden="true" />
              </span>
              <span>Cổng Giảng viên</span>
            </SheetTitle>
          </SheetHeader>

          <nav aria-label="Menu Giảng viên" className="mt-4 flex-1 space-y-1">
            {TEACHER_NAV_ITEMS.map((item) => {
              const Icon = item.icon;
              return (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.end}
                  onClick={() => setMobileOpen(false)}
                  className={({ isActive }) =>
                    cn(
                      'flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors',
                      isActive
                        ? 'bg-accent text-accent-foreground font-semibold'
                        : 'text-foreground/80 hover:bg-muted'
                    )
                  }
                >
                  <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                  <span>{item.label}</span>
                </NavLink>
              );
            })}
          </nav>

          <div className="border-t border-border pt-4">
            <Button
              className="w-full"
              onClick={() => {
                setMobileOpen(false);
                navigate('/teacher/quizzes');
              }}
            >
              <Plus className="h-4 w-4" aria-hidden="true" />
              Tạo Quiz mới
            </Button>
          </div>
        </SheetContent>
      </Sheet>
    </header>
  );
}
