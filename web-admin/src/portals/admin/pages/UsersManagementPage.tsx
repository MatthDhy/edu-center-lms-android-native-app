import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Download,
  KeyRound,
  Lock,
  MoreHorizontal,
  Pencil,
  Plus,
  RefreshCw,
  Search,
  Trash2,
  Unlock,
  Upload,
  UserCheck,
  Users,
  UserX,
} from 'lucide-react';
import { toast } from 'sonner';
import { usersApi } from '@/api/endpoints/users';
import { queryKeys } from '@/api/query-keys';
import type { UserDto, UserStatus } from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { DataTable, type DataColumn } from '@/components/shared/DataTable';
import { DateText } from '@/components/shared/DateText';
import { ErrorState } from '@/components/shared/ErrorState';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatCard } from '@/components/shared/StatCard';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Avatar, AvatarFallback, AvatarImage } from '@/components/ui/avatar';
import { Button } from '@/components/ui/button';
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu';
import { Input } from '@/components/ui/input';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { downloadBlob } from '@/lib/month';
import { ImportUsersModal } from '../components/ImportUsersModal';
import { ResetPasswordModal } from '../components/ResetPasswordModal';
import { UserFormModal } from '../components/UserFormModal';

interface UsersManagementPageProps {
  role: 'STUDENT' | 'TEACHER';
}

export function UsersManagementPage({ role }: UsersManagementPageProps) {
  const qc = useQueryClient();
  const isTeacher = role === 'TEACHER';
  const entityLabel = isTeacher ? 'giảng viên' : 'học viên';

  const [searchInput, setSearchInput] = React.useState('');
  const [search, setSearch] = React.useState('');
  const [statusFilter, setStatusFilter] = React.useState<'ALL' | UserStatus>('ALL');

  const [formModal, setFormModal] = React.useState<{ open: boolean; user: UserDto | null }>({
    open: false,
    user: null,
  });
  const [importOpen, setImportOpen] = React.useState(false);
  const [resetTarget, setResetTarget] = React.useState<UserDto | null>(null);
  const [statusTarget, setStatusTarget] = React.useState<{
    user: UserDto;
    nextStatus: UserStatus;
  } | null>(null);
  const [deleteTarget, setDeleteTarget] = React.useState<UserDto | null>(null);
  const [actionLoading, setActionLoading] = React.useState(false);

  React.useEffect(() => {
    const timer = setTimeout(() => setSearch(searchInput.trim()), 300);
    return () => clearTimeout(timer);
  }, [searchInput]);

  const queryParams = {
    role,
    status: statusFilter === 'ALL' ? undefined : statusFilter,
    search: search || undefined,
  };

  const usersQuery = useQuery({
    queryKey: queryKeys.users(queryParams),
    queryFn: () => usersApi.list(queryParams).then((r) => r.data),
  });

  const invalidateUsers = () => {
    void qc.invalidateQueries({ queryKey: ['admin', 'users'] });
  };

  const users = usersQuery.data ?? [];
  const activeCount = users.filter((u) => u.status === 'ACTIVE').length;
  const lockedCount = users.filter((u) => u.status === 'LOCKED').length;
  const pendingPwCount = users.filter((u) => u.mustChangePassword).length;

  const handleDownloadTemplate = async () => {
    try {
      const blob = await usersApi.importTemplate();
      downloadBlob(blob, 'users_template.xlsx');
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không tải được file mẫu');
    }
  };

  const handleToggleStatus = async () => {
    if (!statusTarget) return;
    setActionLoading(true);
    try {
      await usersApi.updateStatus(statusTarget.user.id, statusTarget.nextStatus);
      toast.success(
        statusTarget.nextStatus === 'LOCKED'
          ? `Đã khóa tài khoản ${statusTarget.user.fullName}`
          : `Đã mở khóa tài khoản ${statusTarget.user.fullName}`
      );
      setStatusTarget(null);
      invalidateUsers();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể cập nhật trạng thái');
    } finally {
      setActionLoading(false);
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    setActionLoading(true);
    try {
      await usersApi.remove(deleteTarget.id);
      toast.success(`Đã xóa tài khoản ${deleteTarget.fullName}`);
      setDeleteTarget(null);
      invalidateUsers();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể xóa tài khoản');
    } finally {
      setActionLoading(false);
    }
  };

  const columns: DataColumn<UserDto>[] = [
    {
      key: 'user',
      header: isTeacher ? 'Giảng viên' : 'Học viên',
      cell: (u) => {
        const initials = u.fullName
          .split(' ')
          .filter(Boolean)
          .slice(-2)
          .map((s) => s[0]?.toUpperCase() ?? '')
          .join('');
        return (
          <div className="flex items-center gap-3 min-w-[180px]">
            <Avatar className="h-9 w-9">
              <AvatarImage src={u.avatarUrl ?? undefined} alt={u.fullName} />
              <AvatarFallback>{initials || '?'}</AvatarFallback>
            </Avatar>
            <div className="min-w-0">
              <div className="font-semibold text-foreground truncate">{u.fullName}</div>
              <div className="text-xs text-muted-foreground tabular-nums">#{u.id}</div>
            </div>
          </div>
        );
      },
    },
    {
      key: 'contact',
      header: 'Liên hệ',
      cell: (u) => (
        <div className="space-y-0.5 min-w-[190px]">
          <div className="text-sm text-foreground">{u.email}</div>
          <div className="text-xs text-muted-foreground tabular-nums">{u.phone || '—'}</div>
        </div>
      ),
    },
    {
      key: 'status',
      header: 'Trạng thái',
      cell: (u) => <StatusBadge status={u.status} />,
    },
    {
      key: 'password',
      header: 'Mật khẩu',
      cell: (u) =>
        u.mustChangePassword ? (
          <StatusBadge status="PENDING" label="Chưa đổi MK" tone="warning" />
        ) : (
          <StatusBadge status="ACTIVE" label="Đã đổi" tone="neutral" />
        ),
    },
    {
      key: 'createdAt',
      header: 'Ngày tạo',
      cell: (u) => <DateText value={u.createdAt} className="text-xs text-muted-foreground" />,
    },
    {
      key: 'actions',
      header: <span className="sr-only">Thao tác</span>,
      headerClassName: 'text-right',
      className: 'text-right',
      cell: (u) => (
        <DropdownMenu>
          <DropdownMenuTrigger
            aria-label={`Thao tác cho ${u.fullName}`}
            className="inline-flex h-8 w-8 items-center justify-center rounded-md border border-border bg-card hover:bg-accent focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
          >
            <MoreHorizontal className="h-4 w-4" aria-hidden="true" />
          </DropdownMenuTrigger>
          <DropdownMenuContent align="end">
            <DropdownMenuItem onClick={() => setFormModal({ open: true, user: u })}>
              <Pencil className="h-4 w-4" aria-hidden="true" />
              Sửa thông tin
            </DropdownMenuItem>
            <DropdownMenuItem onClick={() => setResetTarget(u)}>
              <KeyRound className="h-4 w-4" aria-hidden="true" />
              Cấp lại mật khẩu tạm
            </DropdownMenuItem>
            {u.status === 'ACTIVE' ? (
              <DropdownMenuItem
                onClick={() => setStatusTarget({ user: u, nextStatus: 'LOCKED' })}
              >
                <Lock className="h-4 w-4" aria-hidden="true" />
                Khóa tài khoản
              </DropdownMenuItem>
            ) : (
              <DropdownMenuItem
                onClick={() => setStatusTarget({ user: u, nextStatus: 'ACTIVE' })}
              >
                <Unlock className="h-4 w-4" aria-hidden="true" />
                Mở khóa tài khoản
              </DropdownMenuItem>
            )}
            <DropdownMenuSeparator />
            <DropdownMenuItem className="text-destructive" onClick={() => setDeleteTarget(u)}>
              <Trash2 className="h-4 w-4" aria-hidden="true" />
              Xóa tài khoản
            </DropdownMenuItem>
          </DropdownMenuContent>
        </DropdownMenu>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title={isTeacher ? 'Quản lý Giảng viên' : 'Quản lý Học viên'}
        description={`Danh sách tài khoản ${entityLabel}, nhập hàng loạt từ Excel và cấp mật khẩu tạm.`}
        actions={
          <>
            <Button variant="outline" size="sm" onClick={() => void handleDownloadTemplate()}>
              <Download className="h-4 w-4" aria-hidden="true" />
              Tải file mẫu .xlsx
            </Button>
            <Button variant="outline" size="sm" onClick={() => setImportOpen(true)}>
              <Upload className="h-4 w-4" aria-hidden="true" />
              Nhập Excel
            </Button>
            <Button size="sm" onClick={() => setFormModal({ open: true, user: null })}>
              <Plus className="h-4 w-4" aria-hidden="true" />
              Thêm {entityLabel}
            </Button>
          </>
        }
      />

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          label={`Tổng ${entityLabel}`}
          value={users.length}
          hint="theo bộ lọc hiện tại"
          icon={Users}
          loading={usersQuery.isLoading}
        />
        <StatCard
          label="Đang hoạt động"
          value={activeCount}
          icon={UserCheck}
          loading={usersQuery.isLoading}
        />
        <StatCard
          label="Đã khóa"
          value={lockedCount}
          icon={UserX}
          loading={usersQuery.isLoading}
        />
        <StatCard
          label="Chưa đổi mật khẩu"
          value={pendingPwCount}
          icon={KeyRound}
          loading={usersQuery.isLoading}
        />
      </div>

      {/* Filters */}
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
        <div className="relative flex-1 max-w-sm">
          <Search
            className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground"
            aria-hidden="true"
          />
          <Input
            value={searchInput}
            onChange={(e) => setSearchInput(e.target.value)}
            placeholder="Tìm theo tên, email, SĐT..."
            className="pl-9"
          />
        </div>
        <div className="w-full sm:w-48">
          <Select
            value={statusFilter}
            onValueChange={(v) => setStatusFilter(v as 'ALL' | UserStatus)}
          >
            <SelectTrigger aria-label="Lọc trạng thái">
              <SelectValue placeholder="Tất cả trạng thái" />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="ALL">Tất cả trạng thái</SelectItem>
              <SelectItem value="ACTIVE">Đang hoạt động</SelectItem>
              <SelectItem value="LOCKED">Đã khóa</SelectItem>
            </SelectContent>
          </Select>
        </div>
        <Button
          variant="outline"
          size="icon"
          aria-label="Làm mới danh sách"
          onClick={() => void usersQuery.refetch()}
        >
          <RefreshCw
            className={`h-4 w-4 ${usersQuery.isFetching ? 'animate-spin' : ''}`}
            aria-hidden="true"
          />
        </Button>
      </div>

      {usersQuery.isError ? (
        <ErrorState
          message={usersQuery.error.message}
          onRetry={() => void usersQuery.refetch()}
        />
      ) : (
        <DataTable
          data={users}
          columns={columns}
          rowKey={(u) => u.id}
          loading={usersQuery.isLoading}
          stickyFirstCol
          stickyLastCol
          emptyTitle={`Chưa có ${entityLabel} nào`}
          emptyDescription="Hãy thêm mới tài khoản hoặc nhập danh sách từ tệp Excel."
          emptyAction={
            <Button size="sm" onClick={() => setFormModal({ open: true, user: null })}>
              <Plus className="h-4 w-4" aria-hidden="true" />
              Thêm {entityLabel} đầu tiên
            </Button>
          }
        />
      )}

      <UserFormModal
        open={formModal.open}
        onOpenChange={(open) => setFormModal((prev) => ({ ...prev, open }))}
        user={formModal.user}
        defaultRole={role}
        onSaved={invalidateUsers}
      />

      <ImportUsersModal
        open={importOpen}
        onOpenChange={setImportOpen}
        onDone={invalidateUsers}
      />

      <ResetPasswordModal
        open={Boolean(resetTarget)}
        onOpenChange={(open) => !open && setResetTarget(null)}
        user={resetTarget}
        onSuccess={invalidateUsers}
      />

      <ConfirmDialog
        open={Boolean(statusTarget)}
        onOpenChange={(open) => !open && setStatusTarget(null)}
        title={
          statusTarget?.nextStatus === 'LOCKED' ? 'Khóa tài khoản' : 'Mở khóa tài khoản'
        }
        description={
          statusTarget
            ? statusTarget.nextStatus === 'LOCKED'
              ? `Khóa tài khoản của ${statusTarget.user.fullName} (${statusTarget.user.email})? Người dùng sẽ bị đăng xuất ngay lập tức.`
              : `Mở khóa lại tài khoản của ${statusTarget.user.fullName}?`
            : ''
        }
        confirmLabel={statusTarget?.nextStatus === 'LOCKED' ? 'Khóa tài khoản' : 'Mở khóa'}
        variant={statusTarget?.nextStatus === 'LOCKED' ? 'destructive' : 'default'}
        loading={actionLoading}
        onConfirm={handleToggleStatus}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title="Xóa tài khoản vĩnh viễn"
        description={
          deleteTarget
            ? `Xóa vĩnh viễn tài khoản ${deleteTarget.fullName} (${deleteTarget.email})? Chỉ xóa được khi chưa phát sinh dữ liệu; nếu đã có dữ liệu hệ thống sẽ báo lỗi và gợi ý Khóa tài khoản.`
            : ''
        }
        confirmLabel="Xóa vĩnh viễn"
        variant="destructive"
        loading={actionLoading}
        onConfirm={handleDelete}
      />
    </div>
  );
}
