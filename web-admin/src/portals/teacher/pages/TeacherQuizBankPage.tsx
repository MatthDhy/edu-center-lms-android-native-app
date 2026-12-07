import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, CopyPlus, Eye, Library, Loader2, RefreshCw } from 'lucide-react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { toast } from 'sonner';
import { assessmentsApi } from '@/api/endpoints/assessments';
import { teacherApi } from '@/api/endpoints/teacher';
import { queryKeys } from '@/api/query-keys';
import type { QuizBankItemDto } from '@/api/types';
import { DateText } from '@/components/shared/DateText';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { PageHeader } from '@/components/shared/PageHeader';
import { QuizPreviewDialog } from '@/components/shared/QuizPreviewDialog';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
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
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs';

export function TeacherQuizBankPage() {
  const navigate = useNavigate();
  const qc = useQueryClient();
  const [searchParams] = useSearchParams();
  const preselectedCourseId = searchParams.get('courseId') || '';

  const [scope, setScope] = React.useState<'mine' | 'shared'>('mine');
  const [gradeLevel, setGradeLevel] = React.useState('');
  const [subject, setSubject] = React.useState('');
  const [previewId, setPreviewId] = React.useState<number | null>(null);

  const [cloneTarget, setCloneTarget] = React.useState<QuizBankItemDto | null>(null);
  const [targetCourseId, setTargetCourseId] = React.useState(preselectedCourseId);
  const [cloneTitle, setCloneTitle] = React.useState('');
  const [cloning, setCloning] = React.useState(false);

  const coursesQuery = useQuery({
    queryKey: queryKeys.teacherCourses,
    queryFn: () => teacherApi.myCourses().then((r) => r.data),
  });

  const courses = coursesQuery.data ?? [];

  React.useEffect(() => {
    if (coursesQuery.isLoading) return;
    if (courses.length === 0) {
      if (targetCourseId) setTargetCourseId('');
      return;
    }
    if (!targetCourseId || !courses.some((c) => String(c.id) === targetCourseId)) {
      const validPre =
        preselectedCourseId && courses.some((c) => String(c.id) === preselectedCourseId)
          ? preselectedCourseId
          : String(courses[0].id);
      setTargetCourseId(validPre);
    }
  }, [coursesQuery.isLoading, courses, targetCourseId, preselectedCourseId]);

  const bankQuery = useQuery({
    queryKey: queryKeys.teacherQuizBank({
      scope,
      gradeLevel: gradeLevel.trim() || undefined,
      subject: subject.trim() || undefined,
    }),
    queryFn: () =>
      assessmentsApi
        .teacherBank({
          scope,
          gradeLevel: gradeLevel.trim() || undefined,
          subject: subject.trim() || undefined,
        })
        .then((r) => r.data),
  });

  const openCloneDialog = (item: QuizBankItemDto) => {
    setCloneTarget(item);
    setCloneTitle(item.title);
    if (preselectedCourseId && courses.some((c) => String(c.id) === preselectedCourseId)) {
      setTargetCourseId(preselectedCourseId);
    } else if (
      courses[0] &&
      (!targetCourseId || !courses.some((c) => String(c.id) === targetCourseId))
    ) {
      setTargetCourseId(String(courses[0].id));
    }
  };

  const handleClone = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!cloneTarget || !targetCourseId) return;
    setCloning(true);
    try {
      const res = await assessmentsApi.cloneFromBank(cloneTarget.id, {
        courseId: Number(targetCourseId),
        title: cloneTitle.trim() || undefined,
      });
      toast.success('Đã sao chép đề về lớp học (bản nháp)');
      setCloneTarget(null);
      void qc.invalidateQueries({ queryKey: ['teacher', 'quizzes'] });
      void qc.invalidateQueries({ queryKey: queryKeys.courseQuizzes(Number(targetCourseId)) });
      navigate(`/teacher/quizzes/${res.data.id}/edit`);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể sao chép đề');
    } finally {
      setCloning(false);
    }
  };

  const items = bankQuery.data ?? [];

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <Button variant="ghost" size="sm" onClick={() => navigate('/teacher/quizzes')}>
          <ArrowLeft className="h-4 w-4" aria-hidden="true" />
          Quay lại Danh sách Quiz
        </Button>
        <PageHeader
          title="Kho Quiz dùng chung"
          description="Lưu trữ đề mẫu cá nhân hoặc sử dụng đề được Admin chia sẻ và giao nhanh cho lớp học (Clone-on-assign)."
        />
      </div>

      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <Tabs value={scope} onValueChange={(v) => setScope(v as 'mine' | 'shared')}>
          <TabsList>
            <TabsTrigger value="mine">Đề của tôi</TabsTrigger>
            <TabsTrigger value="shared">Được Admin chia sẻ</TabsTrigger>
          </TabsList>
        </Tabs>

        <div className="flex flex-wrap items-center gap-2">
          <Input
            value={gradeLevel}
            onChange={(e) => setGradeLevel(e.target.value)}
            placeholder="Khối lớp (VD: 10, 11, 12)"
            className="w-40"
          />
          <Input
            value={subject}
            onChange={(e) => setSubject(e.target.value)}
            placeholder="Môn học (VD: Toán)"
            className="w-44"
          />
          <Button
            variant="outline"
            size="icon"
            aria-label="Làm mới Kho Quiz"
            onClick={() => void bankQuery.refetch()}
          >
            <RefreshCw
              className={`h-4 w-4 ${bankQuery.isFetching ? 'animate-spin' : ''}`}
              aria-hidden="true"
            />
          </Button>
        </div>
      </div>

      {bankQuery.isLoading ? (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          <Skeleton className="h-36 w-full" />
          <Skeleton className="h-36 w-full" />
        </div>
      ) : bankQuery.isError ? (
        <ErrorState message={bankQuery.error.message} onRetry={() => void bankQuery.refetch()} />
      ) : items.length === 0 ? (
        <EmptyState
          icon={Library}
          title={
            scope === 'mine'
              ? 'Bạn chưa lưu đề mẫu nào vào Kho Quiz'
              : 'Chưa có đề nào được Admin chia sẻ cho bạn'
          }
          description={
            scope === 'mine'
              ? 'Mở trình soạn thảo của một bài Quiz và bấm "Lưu vào Kho Quiz" để tái sử dụng cho nhiều lớp.'
              : 'Khi Quản trị viên cấp quyền sử dụng đề mẫu, đề sẽ xuất hiện tại đây.'
          }
        />
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {items.map((item) => (
            <Card key={item.id}>
              <CardContent className="p-5 space-y-4">
                <div className="space-y-1.5">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <h3 className="font-heading text-base font-semibold text-foreground">
                      {item.title}
                    </h3>
                    <div className="flex items-center gap-1.5">
                      {item.gradeLevel && (
                        <StatusBadge
                          status="INFO"
                          label={`Khối ${item.gradeLevel}`}
                          tone="info"
                        />
                      )}
                      {item.subject && (
                        <StatusBadge
                          status="NEUTRAL"
                          label={item.subject}
                          tone="neutral"
                        />
                      )}
                    </div>
                  </div>
                  {item.description && (
                    <p className="line-clamp-2 text-xs text-muted-foreground">
                      {item.description}
                    </p>
                  )}
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-muted-foreground tabular-nums">
                  <span>
                    <strong className="text-foreground">{item.questionCount}</strong> câu hỏi ·{' '}
                    <strong className="text-foreground">{item.durationMinutes}</strong> phút
                  </span>
                  <span>
                    Tác giả: {item.createdByName || 'Trung tâm'} ·{' '}
                    <DateText value={item.createdAt} />
                  </span>
                </div>

                <div className="flex flex-wrap justify-end gap-2 border-t border-border pt-3">
                  <Button variant="outline" size="sm" onClick={() => setPreviewId(item.id)}>
                    <Eye className="h-4 w-4" aria-hidden="true" />
                    Xem trước đề
                  </Button>
                  <Button size="sm" onClick={() => openCloneDialog(item)}>
                    <CopyPlus className="h-4 w-4" aria-hidden="true" />
                    Giao cho lớp (Clone)
                  </Button>
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      )}

      <QuizPreviewDialog
        open={Boolean(previewId)}
        onOpenChange={(open) => !open && setPreviewId(null)}
        quizId={previewId}
      />

      <Dialog open={Boolean(cloneTarget)} onOpenChange={(open) => !open && setCloneTarget(null)}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>Giao đề cho lớp (Clone-on-assign)</DialogTitle>
            <DialogDescription>
              Tạo bản sao nháp độc lập cho lớp được chọn mà không ảnh hưởng tới đề gốc hay các lớp khác.
            </DialogDescription>
          </DialogHeader>
          <form onSubmit={handleClone} className="mt-4 space-y-4">
            <div className="space-y-1.5">
              <Label>Lớp học đích *</Label>
              <Select value={targetCourseId} onValueChange={setTargetCourseId}>
                <SelectTrigger>
                  <SelectValue placeholder="-- Chọn lớp học --" />
                </SelectTrigger>
                <SelectContent>
                  {courses.map((c) => (
                    <SelectItem key={c.id} value={String(c.id)}>
                      {c.courseName}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="clone-title">Tên đề cho lớp mới</Label>
              <Input
                id="clone-title"
                value={cloneTitle}
                onChange={(e) => setCloneTitle(e.target.value)}
                placeholder={cloneTarget?.title}
              />
            </div>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setCloneTarget(null)}>
                Hủy
              </Button>
              <Button type="submit" disabled={cloning || !targetCourseId}>
                {cloning && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                Sao chép &amp; Mở trình soạn thảo
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>
    </div>
  );
}
