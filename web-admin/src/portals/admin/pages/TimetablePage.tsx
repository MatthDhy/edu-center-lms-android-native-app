import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AlertTriangle,
  CalendarDays,
  ChevronLeft,
  ChevronRight,
  RefreshCw,
} from 'lucide-react';
import { coursesApi } from '@/api/endpoints/courses';
import { queryKeys } from '@/api/query-keys';
import type { LessonDto } from '@/api/types';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { PageHeader } from '@/components/shared/PageHeader';
import { Button } from '@/components/ui/button';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import { cn } from '@/lib/cn';
import { addDays, fmtTime, mondayOf, toIsoDate, WEEKDAYS } from '@/lib/format';
import { LessonFormModal } from '../components/LessonFormModal';

const NO_ROOM = '(Chưa xếp phòng)';

function findConflicts(lessons: LessonDto[]): Set<number> {
  const live = lessons.filter((l) => l.status !== 'CANCELED');
  const bad = new Set<number>();
  for (let i = 0; i < live.length; i++) {
    for (let j = i + 1; j < live.length; j++) {
      const a = live[i];
      const b = live[j];
      const overlap =
        new Date(a.startTime).getTime() < new Date(b.endTime).getTime() &&
        new Date(b.startTime).getTime() < new Date(a.endTime).getTime();
      if (!overlap) continue;
      const sameRoom =
        Boolean(a.room) &&
        Boolean(b.room) &&
        a.room!.trim().toLowerCase() === b.room!.trim().toLowerCase();
      if (sameRoom || a.teacherId === b.teacherId) {
        bad.add(a.id);
        bad.add(b.id);
      }
    }
  }
  return bad;
}

function formatDayMonth(d: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(d.getDate())}/${pad(d.getMonth() + 1)}`;
}

export function TimetablePage() {
  const qc = useQueryClient();
  const [weekStart, setWeekStart] = React.useState(() => mondayOf(new Date()));
  const [teacherFilter, setTeacherFilter] = React.useState('ALL');
  const [editLesson, setEditLesson] = React.useState<LessonDto | null>(null);

  const fromIso = toIsoDate(weekStart);
  const toIso = toIsoDate(addDays(weekStart, 6));

  const query = useQuery({
    queryKey: queryKeys.adminTimetable(fromIso, toIso),
    queryFn: () => coursesApi.timetable(fromIso, toIso).then((r) => r.data),
  });

  const lessons = query.data ?? [];

  const teachers = React.useMemo(() => {
    const map = new Map<number, string>();
    for (const l of lessons) {
      map.set(l.teacherId, l.teacherName);
    }
    return Array.from(map.entries());
  }, [lessons]);

  const visible = React.useMemo(
    () =>
      lessons.filter(
        (l) => teacherFilter === 'ALL' || String(l.teacherId) === teacherFilter
      ),
    [lessons, teacherFilter]
  );

  const conflicts = React.useMemo(() => findConflicts(lessons), [lessons]);

  const rooms = React.useMemo(() => {
    const set = new Set(visible.map((l) => l.room || NO_ROOM));
    return Array.from(set).sort((a, b) =>
      a === NO_ROOM ? 1 : b === NO_ROOM ? -1 : a.localeCompare(b, 'vi')
    );
  }, [visible]);

  const days = Array.from({ length: 7 }, (_, i) => addDays(weekStart, i));
  const todayIso = toIsoDate(new Date());

  const getCellLessons = (room: string, day: Date) => {
    const iso = toIsoDate(day);
    return visible
      .filter((l) => (l.room || NO_ROOM) === room && l.startTime.slice(0, 10) === iso)
      .sort((a, b) => a.startTime.localeCompare(b.startTime));
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="Thời khóa biểu toàn trung tâm"
        description="Theo dõi lịch dạy theo phòng và phát hiện tự động trùng phòng hoặc trùng giảng viên."
      />

      <div className="flex flex-col gap-3 rounded-lg border border-border bg-card p-4 lg:flex-row lg:items-center">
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

        <div className="flex items-center gap-2 lg:ml-auto">
          <div className="w-56">
            <Select value={teacherFilter} onValueChange={setTeacherFilter}>
              <SelectTrigger aria-label="Lọc theo giảng viên">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">Tất cả giảng viên</SelectItem>
                {teachers.map(([id, name]) => (
                  <SelectItem key={id} value={String(id)}>
                    {name}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <Button
            variant="outline"
            size="icon"
            aria-label="Làm mới thời khóa biểu"
            onClick={() => void query.refetch()}
          >
            <RefreshCw
              className={`h-4 w-4 ${query.isFetching ? 'animate-spin' : ''}`}
              aria-hidden="true"
            />
          </Button>
        </div>
      </div>

      {conflicts.size > 0 && (
        <div
          role="alert"
          className="flex items-center gap-2.5 rounded-lg border border-[#FECDCA] bg-[#FEF3F2] px-4 py-3 text-sm font-medium text-[#B42318]"
        >
          <AlertTriangle className="h-4 w-4 shrink-0" aria-hidden="true" />
          <span>
            Phát hiện <strong className="tabular-nums">{conflicts.size}</strong> buổi học bị trùng phòng hoặc trùng giảng viên (viền đỏ). Bấm vào ô buổi học để chỉnh giờ hoặc đổi phòng.
          </span>
        </div>
      )}

      {query.isLoading ? (
        <Skeleton className="h-[360px] w-full" />
      ) : query.isError ? (
        <ErrorState message={query.error.message} onRetry={() => void query.refetch()} />
      ) : rooms.length === 0 ? (
        <EmptyState
          icon={CalendarDays}
          title="Tuần này chưa có buổi học nào"
          description="Hãy vào chi tiết lớp học để thêm buổi hoặc sinh lịch học lặp theo tuần."
        />
      ) : (
        <div className="overflow-x-auto rounded-lg border border-border bg-card">
          <table className="w-full min-w-[980px] border-collapse text-sm">
            <thead>
              <tr className="border-b border-border bg-muted/40">
                <th className="sticky left-0 z-10 w-36 border-r border-border bg-card px-4 py-3 text-left text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                  Phòng
                </th>
                {days.map((d, idx) => {
                  const isToday = toIsoDate(d) === todayIso;
                  return (
                    <th
                      key={idx}
                      className={cn(
                        'px-3 py-3 text-left border-r border-border last:border-r-0',
                        isToday && 'bg-primary text-primary-foreground'
                      )}
                    >
                      <div className="text-[11px] font-medium uppercase tracking-wider opacity-80">
                        {WEEKDAYS[idx]}
                      </div>
                      <div className="font-heading text-sm font-bold tabular-nums">
                        {formatDayMonth(d)}
                      </div>
                    </th>
                  );
                })}
              </tr>
            </thead>
            <tbody>
              {rooms.map((room) => (
                <tr key={room} className="align-top border-b border-border last:border-b-0">
                  <td className="sticky left-0 z-10 border-r border-border bg-card px-4 py-3 font-semibold text-foreground">
                    {room}
                  </td>
                  {days.map((d, idx) => {
                    const items = getCellLessons(room, d);
                    return (
                      <td
                        key={idx}
                        className="min-w-[135px] border-r border-border last:border-r-0 p-2 space-y-1.5"
                      >
                        {items.map((l) => {
                          const hasConflict = conflicts.has(l.id);
                          const canceled = l.status === 'CANCELED';
                          return (
                            <button
                              key={l.id}
                              type="button"
                              onClick={() => setEditLesson(l)}
                              className={cn(
                                'w-full rounded-md border p-2 text-left text-xs transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring cursor-pointer',
                                hasConflict
                                  ? 'border-[#B42318] bg-[#FEF3F2] text-[#B42318]'
                                  : 'border-border bg-muted/40 text-foreground hover:bg-accent',
                                canceled && 'opacity-50 line-through'
                              )}
                            >
                              <div className="font-bold tabular-nums">
                                {fmtTime(l.startTime)}–{fmtTime(l.endTime)}
                              </div>
                              <div className="mt-0.5 truncate font-semibold">{l.courseName}</div>
                              <div className="truncate text-[11px] text-muted-foreground">
                                {l.teacherName}
                              </div>
                            </button>
                          );
                        })}
                      </td>
                    );
                  })}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <LessonFormModal
        open={Boolean(editLesson)}
        onOpenChange={(open) => !open && setEditLesson(null)}
        courseId={editLesson?.courseId}
        lesson={editLesson}
        onSaved={() => {
          void qc.invalidateQueries({ queryKey: ['admin', 'lessons'] });
          if (editLesson?.courseId) {
            void qc.invalidateQueries({ queryKey: queryKeys.courseLessons(editLesson.courseId) });
          }
        }}
      />
    </div>
  );
}
