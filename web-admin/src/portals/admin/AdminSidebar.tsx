import { NavLink, useNavigate } from 'react-router-dom';
import {
  ChevronLeft,
  ChevronRight,
  GraduationCap,
  KeyRound,
  LogOut,
} from 'lucide-react';
import { Avatar, AvatarFallback, AvatarImage } from '@/components/ui/avatar';
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import { useAuth } from '@/auth/AuthProvider';
import { cn } from '@/lib/cn';
import { ADMIN_NAV_GROUPS } from './nav';

interface AdminSidebarProps {
  collapsed: boolean;
  onToggleCollapse?: () => void;
  onNavigate?: () => void;
  mobile?: boolean;
}

export function AdminSidebar({
  collapsed,
  onToggleCollapse,
  onNavigate,
  mobile = false,
}: AdminSidebarProps) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const initials = (user?.fullName ?? 'AD')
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
    <TooltipProvider>
      <div className="flex h-full flex-col bg-card text-foreground">
        {/* Brand */}
        <div
          className={cn(
            'flex h-16 items-center border-b border-border px-4',
            collapsed && !mobile ? 'justify-center px-2' : 'justify-between'
          )}
        >
          <div className="flex items-center gap-2.5 overflow-hidden">
            <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-md bg-primary text-primary-foreground">
              <GraduationCap className="h-4 w-4" aria-hidden="true" />
            </div>
            {(!collapsed || mobile) && (
              <div className="min-w-0">
                <div className="font-heading text-sm font-bold tracking-tight leading-none">
                  CeLeHub
                </div>
                <div className="mt-1 text-[11px] font-medium text-muted-foreground leading-none">
                  Quản trị trung tâm
                </div>
              </div>
            )}
          </div>

          {!mobile && onToggleCollapse && (
            <button
              type="button"
              onClick={onToggleCollapse}
              aria-label={collapsed ? 'Mở rộng thanh bên' : 'Thu gọn thanh bên'}
              className="hidden md:inline-flex xl:hidden h-7 w-7 items-center justify-center rounded-md border border-border text-muted-foreground hover:bg-accent hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring cursor-pointer"
            >
              {collapsed ? (
                <ChevronRight className="h-4 w-4" aria-hidden="true" />
              ) : (
                <ChevronLeft className="h-4 w-4" aria-hidden="true" />
              )}
            </button>
          )}
        </div>

        {/* Navigation groups */}
        <nav aria-label="Điều hướng Quản trị" className="flex-1 overflow-y-auto px-3 py-4 space-y-5">
          {ADMIN_NAV_GROUPS.map((group) => (
            <div key={group.title} className="space-y-1">
              {(!collapsed || mobile) && (
                <div className="px-2.5 pb-1 text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
                  {group.title}
                </div>
              )}
              <div className="space-y-0.5">
                {group.items.map((item) => {
                  const Icon = item.icon;
                  const linkEl = (
                    <NavLink
                      key={item.to}
                      to={item.to}
                      end={item.end}
                      onClick={onNavigate}
                      className={({ isActive }) =>
                        cn(
                          'flex items-center gap-3 rounded-md px-2.5 py-2 text-sm font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring',
                          collapsed && !mobile && 'justify-center px-2',
                          isActive
                            ? 'bg-primary text-primary-foreground'
                            : 'text-foreground/80 hover:bg-accent hover:text-foreground'
                        )
                      }
                    >
                      <Icon className="h-[18px] w-[18px] shrink-0" aria-hidden="true" />
                      {(!collapsed || mobile) && <span className="truncate">{item.label}</span>}
                    </NavLink>
                  );

                  if (collapsed && !mobile) {
                    return (
                      <Tooltip key={item.to}>
                        <TooltipTrigger className="w-full justify-center">{linkEl}</TooltipTrigger>
                        <TooltipContent side="right">{item.label}</TooltipContent>
                      </Tooltip>
                    );
                  }
                  return linkEl;
                })}
              </div>
            </div>
          ))}
        </nav>

        {/* Sticky bottom account */}
        <div className="border-t border-border p-3 space-y-2">
          <div
            className={cn(
              'flex items-center gap-2.5 rounded-md px-1.5 py-1.5',
              collapsed && !mobile && 'justify-center px-0'
            )}
          >
            <Avatar className="h-8 w-8">
              <AvatarImage src={user?.avatarUrl ?? undefined} alt={user?.fullName ?? 'Admin'} />
              <AvatarFallback>{initials}</AvatarFallback>
            </Avatar>
            {(!collapsed || mobile) && (
              <div className="min-w-0 flex-1">
                <div className="truncate text-sm font-semibold leading-tight">
                  {user?.fullName ?? 'Quản trị viên'}
                </div>
                <div className="truncate text-xs text-muted-foreground">Quản trị viên</div>
              </div>
            )}
          </div>

          <div className="space-y-0.5">
            <button
              type="button"
              onClick={() => {
                onNavigate?.();
                navigate('/change-password');
              }}
              aria-label="Đổi mật khẩu"
              className={cn(
                'flex w-full items-center gap-2.5 rounded-md px-2.5 py-1.5 text-sm text-muted-foreground transition-colors hover:bg-accent hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring cursor-pointer',
                collapsed && !mobile && 'justify-center px-2'
              )}
            >
              <KeyRound className="h-4 w-4 shrink-0" aria-hidden="true" />
              {(!collapsed || mobile) && <span>Đổi mật khẩu</span>}
            </button>

            <button
              type="button"
              onClick={() => void handleLogout()}
              aria-label="Đăng xuất"
              className={cn(
                'flex w-full items-center gap-2.5 rounded-md px-2.5 py-1.5 text-sm text-destructive transition-colors hover:bg-destructive/10 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring cursor-pointer',
                collapsed && !mobile && 'justify-center px-2'
              )}
            >
              <LogOut className="h-4 w-4 shrink-0" aria-hidden="true" />
              {(!collapsed || mobile) && <span>Đăng xuất</span>}
            </button>
          </div>
        </div>
      </div>
    </TooltipProvider>
  );
}
