import { useQuery } from '@tanstack/react-query';
import { BookOpen, CalendarDays, ChevronRight, Users } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { teacherApi } from '@/api/endpoints/teacher';
import { queryKeys } from '@/api/query-keys';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Card, CardContent } from '@/components/ui/card';
import { Skeleton } from '@/components/ui/skeleton';

export function TeacherCoursesPage() {
  const navigate = useNavigate();

  const coursesQuery = useQuery({
    queryKey: queryKeys.teacherCourses,
    queryFn: () => teacherApi.myCourses().then((r) => r.data),
  });

  const courses = coursesQuery.data ?? [];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Lớp của tôi"
        description="Danh sách các lớp học bạn đang trực tiếp phụ trách giảng dạy."
      />

      {coursesQuery.isLoading ? (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {Array.from({ length: 6 }).map((_, idx) => (
            <Skeleton key={idx} className="h-36 w-full" />
          ))}
        </div>
      ) : coursesQuery.isError ? (
        <ErrorState
          message={coursesQuery.error.message}
          onRetry={() => void coursesQuery.refetch()}
        />
      ) : courses.length === 0 ? (
        <EmptyState
          icon={BookOpen}
          title="Chưa có lớp học nào"
          description="Bạn chưa được quản trị viên phân công giảng dạy lớp học nào."
        />
      ) : (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {courses.map((c) => {
            const total = c.totalSessions || c.lessonCount || 0;
            const pct = total > 0 ? Math.min(100, Math.round((c.heldCount * 100) / total)) : 0;
            return (
              <Card
                key={c.id}
                className="transition-colors hover:border-primary/50 cursor-pointer"
                onClick={() => navigate(`/teacher/courses/${c.id}`)}
              >
                <CardContent className="p-5 space-y-4">
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <h2 className="font-heading text-lg font-semibold text-foreground truncate">
                        {c.courseName}
                      </h2>
                      <p className="mt-1 line-clamp-2 text-xs text-muted-foreground">
                        {c.description || 'Không có mô tả'}
                      </p>
                    </div>
                    <StatusBadge status={c.status} />
                  </div>

                  <div className="space-y-1.5">
                    <div className="flex items-center justify-between text-xs tabular-nums">
                      <span className="inline-flex items-center gap-1 text-muted-foreground">
                        <CalendarDays className="h-3.5 w-3.5" aria-hidden="true" />
                        Tiến độ {c.heldCount}/{total || '?'} buổi
                      </span>
                      <span className="font-semibold text-primary">{pct}%</span>
                    </div>
                    <div className="h-1.5 w-full overflow-hidden rounded-full bg-muted">
                      <div className="h-full bg-primary" style={{ width: `${pct}%` }} />
                    </div>
                  </div>

                  <div className="flex items-center justify-between border-t border-border pt-3 text-xs">
                    <span className="inline-flex items-center gap-1.5 font-medium text-foreground tabular-nums">
                      <Users className="h-3.5 w-3.5 text-muted-foreground" aria-hidden="true" />
                      {c.studentCount} học viên
                    </span>
                    <span className="inline-flex items-center gap-1 font-semibold text-primary">
                      Mở lớp học
                      <ChevronRight className="h-4 w-4" aria-hidden="true" />
                    </span>
                  </div>
                </CardContent>
              </Card>
            );
          })}
        </div>
      )}
    </div>
  );
}
