import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  CalendarDays,
  Eye,
  MoreHorizontal,
  Pencil,
  Plus,
  RefreshCw,
  School,
  Search,
  Trash2,
  Users,
} from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { coursesApi } from '@/api/endpoints/courses';
import { usersApi } from '@/api/endpoints/users';
import { queryKeys } from '@/api/query-keys';
import type { CourseDto, CourseStatus } from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { DataTable, type DataColumn } from '@/components/shared/DataTable';
import { ErrorState } from '@/components/shared/ErrorState';
import { MoneyText } from '@/components/shared/MoneyText';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatCard } from '@/components/shared/StatCard';
import { StatusBadge } from '@/components/shared/StatusBadge';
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
import { CourseFormModal } from '../components/CourseFormModal';

export function CoursesPage() {
  const navigate = useNavigate();
  const qc = useQueryClient();

  const [searchInput, setSearchInput] = React.useState('');
  const [search, setSearch] = React.useState('');
  const [statusFilter, setStatusFilter] = React.useState<'ALL' | CourseStatus>('ALL');
  const [teacherFilter, setTeacherFilter] = React.useState('ALL');

  const [formModal, setFormModal] = React.useState<{ open: boolean; course: CourseDto | null }>({
    open: false,
    course: null,
  });
  const [deleteTarget, setDeleteTarget] = React.useState<CourseDto | null>(null);
  const [deleting, setDeleting] = React.useState(false);

  React.useEffect(() => {
    const t = setTimeout(() => setSearch(searchInput.trim()), 300);
    return () => clearTimeout(t);
  }, [searchInput]);

  const teachersQuery = useQuery({
    queryKey: queryKeys.users({ role: 'TEACHER', status: 'ACTIVE' }),
    queryFn: () => usersApi.list({ role: 'TEACHER', status: 'ACTIVE' }).then((r) => r.data),
  });

  const params = {
    status: statusFilter === 'ALL' ? undefined : statusFilter,
    teacherId: teacherFilter === 'ALL' ? undefined : Number(teacherFilter),
    search: search || undefined,
  };

  const coursesQuery = useQuery({
    queryKey: queryKeys.courses(params),
    queryFn: () => coursesApi.list(params).then((r) => r.data),
  });

  const invalidate = () => {
    void qc.invalidateQueries({ queryKey: ['admin', 'courses'] });
  };

  const courses = coursesQuery.data ?? [];
  const teachers = teachersQuery.data ?? [];
  const activeCourses = courses.filter((c) => c.status === 'ACTIVE');
  const totalStudents = activeCourses.reduce((s, c) => s + (c.studentCount ?? 0), 0);
  const totalLessons = activeCourses.reduce((s, c) => s + (c.lessonCount ?? 0), 0);

  const handleDeleteCourse = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    try {
      await coursesApi.remove(deleteTarget.id);
      toast.success(`Đã xóa lớp ${deleteTarget.courseName}`);
      setDeleteTarget(null);
      invalidate();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể xóa lớp học');
    } finally {
      setDeleting(false);
    }
  };

  const columns: DataColumn<CourseDto>[] = [
    {
      key: 'course',
      header: 'Lớp học',
      cell: (c) => (
        <div className="min-w-[170px]">
          <button
            type="button"
            onClick={() => navigate(`/admin/courses/${c.id}`)}
            className="text-left font-semibold text-foreground hover:underline cursor-pointer"
          >
            {c.courseName}
          </button>
          <div className="text-xs text-muted-foreground tabular-nums">Mã lớp #{c.id}</div>
        </div>
      ),
    },
    {
      key: 'teacher',
      header: 'Giảng viên',
      cell: (c) => <span className="text-sm">{c.teacherName}</span>,
    },
    {
      key: 'fee',
      header: 'Học phí',
      cell: (c) => <MoneyText amount={c.tuitionFee} className="font-semibold" />,
    },
    {
      key: 'students',
      header: 'Sĩ số',
      headerClassName: 'text-center',
      className: 'text-center font-bold tabular-nums',
      cell: (c) => c.studentCount,
    },
    {
      key: 'progress',
      header: 'Tiến độ',
      cell: (c) => {
        const total = c.totalSessions || c.lessonCount || 0;
        const pct = total > 0 ? Math.min(100, Math.round((c.heldCount * 100) / total)) : 0;
        return (
          <div className="min-w-[150px] space-y-1">
            <div className="flex items-center justify-between text-xs tabular-nums">
              <span className="font-medium">
                {c.heldCount}/{total || '?'} buổi
              </span>
              <span className="text-muted-foreground">{pct}%</span>
            </div>
            <div className="h-1.5 w-full overflow-hidden rounded-full bg-muted">
              <div className="h-full bg-primary" style={{ width: `${pct}%` }} />
            </div>
          </div>
        );
      },
    },
    {
      key: 'status',
      header: 'Trạng thái',
      cell: (c) => <StatusBadge status={c.status} />,
    },
    {
      key: 'actions',
      header: <span className="sr-only">Thao tác</span>,
      headerClassName: 'text-right',
      className: 'text-right',
      cell: (c) => (
        <DropdownMenu>
          <DropdownMenuTrigger
            aria-label={`Thao tác cho lớp ${c.courseName}`}
            className="inline-flex h-8 w-8 items-center justify-center rounded-md border border-border bg-card hover:bg-accent focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
          >
            <MoreHorizontal className="h-4 w-4" aria-hidden="true" />
          </DropdownMenuTrigger>
          <DropdownMenuContent align="end">
            <DropdownMenuItem onClick={() => navigate(`/admin/courses/${c.id}`)}>
              <Eye className="h-4 w-4" aria-hidden="true" />
              Xem chi tiết
            </DropdownMenuItem>
            <DropdownMenuItem onClick={() => setFormModal({ open: true, course: c })}>
              <Pencil className="h-4 w-4" aria-hidden="true" />
              Sửa thông tin
            </DropdownMenuItem>
            <DropdownMenuSeparator />
            <DropdownMenuItem className="text-destructive" onClick={() => setDeleteTarget(c)}>
              <Trash2 className="h-4 w-4" aria-hidden="true" />
              Xóa lớp học
            </DropdownMenuItem>
          </DropdownMenuContent>
        </DropdownMenu>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Quản lý Lớp học"
        description="Thiết lập lớp học, giảng viên phụ trách, lịch học, học viên và tài liệu."
        actions={
          <Button size="sm" onClick={() => setFormModal({ open: true, course: null })}>
            <Plus className="h-4 w-4" aria-hidden="true" />
            Tạo lớp mới
          </Button>
        }
      />

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          label="Tổng lớp học"
          value={courses.length}
          hint="theo bộ lọc hiện tại"
          icon={School}
          loading={coursesQuery.isLoading}
        />
        <StatCard
          label="Lớp đang mở"
          value={activeCourses.length}
          icon={CalendarDays}
          loading={coursesQuery.isLoading}
        />
        <StatCard
          label="Học viên đang học"
          value={totalStudents}
          hint="trong các lớp mở"
          icon={Users}
          loading={coursesQuery.isLoading}
        />
        <StatCard
          label="Buổi đã xếp lịch"
          value={totalLessons}
          icon={CalendarDays}
          loading={coursesQuery.isLoading}
        />
      </div>

      <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
        <div className="relative flex-1 max-w-sm">
          <Search
            className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground"
            aria-hidden="true"
          />
          <Input
            value={searchInput}
            onChange={(e) => setSearchInput(e.target.value)}
            placeholder="Tìm theo tên lớp..."
            className="pl-9"
          />
        </div>

        <div className="w-full sm:w-44">
          <Select
            value={statusFilter}
            onValueChange={(v) => setStatusFilter(v as 'ALL' | CourseStatus)}
          >
            <SelectTrigger aria-label="Lọc trạng thái lớp">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="ALL">Mọi trạng thái</SelectItem>
              <SelectItem value="ACTIVE">Đang hoạt động</SelectItem>
              <SelectItem value="CLOSED">Đã đóng</SelectItem>
            </SelectContent>
          </Select>
        </div>

        <div className="w-full sm:w-52">
          <Select value={teacherFilter} onValueChange={setTeacherFilter}>
            <SelectTrigger aria-label="Lọc giảng viên">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="ALL">Mọi giảng viên</SelectItem>
              {teachers.map((t) => (
                <SelectItem key={t.id} value={String(t.id)}>
                  {t.fullName}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>

        <Button
          variant="outline"
          size="icon"
          aria-label="Làm mới danh sách lớp"
          onClick={() => void coursesQuery.refetch()}
        >
          <RefreshCw
            className={`h-4 w-4 ${coursesQuery.isFetching ? 'animate-spin' : ''}`}
            aria-hidden="true"
          />
        </Button>
      </div>

      {coursesQuery.isError ? (
        <ErrorState
          message={coursesQuery.error.message}
          onRetry={() => void coursesQuery.refetch()}
        />
      ) : (
        <DataTable
          data={courses}
          columns={columns}
          rowKey={(c) => c.id}
          loading={coursesQuery.isLoading}
          stickyFirstCol
          stickyLastCol
          emptyTitle="Chưa có lớp học nào"
          emptyDescription="Tạo lớp học đầu tiên để bắt đầu xếp lịch và học viên."
          emptyAction={
            <Button size="sm" onClick={() => setFormModal({ open: true, course: null })}>
              <Plus className="h-4 w-4" aria-hidden="true" />
              Tạo lớp đầu tiên
            </Button>
          }
        />
      )}

      <CourseFormModal
        open={formModal.open}
        onOpenChange={(open) => setFormModal((prev) => ({ ...prev, open }))}
        course={formModal.course}
        teachers={teachers}
        onSaved={invalidate}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title="Xóa lớp học"
        description={
          deleteTarget
            ? `Xóa vĩnh viễn lớp "${deleteTarget.courseName}"? Chỉ xóa được khi lớp chưa có dữ liệu phát sinh; nếu đã có buổi học/học viên/hóa đơn, hệ thống sẽ báo lỗi và gợi ý chuyển sang Đã đóng (CLOSED).`
            : ''
        }
        confirmLabel="Xóa lớp"
        variant="destructive"
        loading={deleting}
        onConfirm={handleDeleteCourse}
      />
    </div>
  );
}
