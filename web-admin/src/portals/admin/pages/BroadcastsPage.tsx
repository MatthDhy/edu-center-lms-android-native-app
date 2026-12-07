import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  BookOpen,
  GraduationCap,
  History,
  Loader2,
  Megaphone,
  School,
  Send,
  Trash2,
  Users,
} from 'lucide-react';
import { toast } from 'sonner';
import { coursesApi } from '@/api/endpoints/courses';
import { notificationsApi } from '@/api/endpoints/notifications';
import { queryKeys } from '@/api/query-keys';
import type { BroadcastLogDto } from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { DataTable, type DataColumn } from '@/components/shared/DataTable';
import { DateText } from '@/components/shared/DateText';
import { ErrorState } from '@/components/shared/ErrorState';
import { FileDropzone } from '@/components/shared/FileDropzone';
import { PageHeader } from '@/components/shared/PageHeader';
import { PhoneImagePreview } from '@/components/shared/PhoneImagePreview';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import {
  Pagination,
  PaginationContent,
  PaginationItem,
  PaginationLink,
  PaginationNext,
  PaginationPrevious,
} from '@/components/ui/pagination';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { cn } from '@/lib/cn';

const TARGETS = [
  { id: 'ALL', label: 'Toàn trung tâm', hint: 'Mọi học viên & giảng viên đang hoạt động', icon: Users },
  { id: 'STUDENTS', label: 'Học viên', hint: 'Chỉ học viên đang hoạt động', icon: GraduationCap },
  { id: 'TEACHERS', label: 'Giảng viên', hint: 'Chỉ giảng viên đang hoạt động', icon: BookOpen },
  { id: 'COURSE', label: 'Theo 1 lớp', hint: 'Học viên đang học & GV của lớp đó', icon: School },
] as const;

type TargetType = (typeof TARGETS)[number]['id'];

const TARGET_BADGE_MAP: Record<TargetType, string> = {
  ALL: 'Toàn trung tâm',
  STUDENTS: 'Học viên',
  TEACHERS: 'Giảng viên',
  COURSE: 'Theo lớp',
};

export function BroadcastsPage() {
  const qc = useQueryClient();
  const [tab, setTab] = React.useState('compose');

  // Compose state
  const [target, setTarget] = React.useState<TargetType>('ALL');
  const [courseId, setCourseId] = React.useState('');
  const [title, setTitle] = React.useState('');
  const [content, setContent] = React.useState('');
  const [image, setImage] = React.useState<File | null>(null);
  const [confirmOpen, setConfirmOpen] = React.useState(false);
  const [sending, setSending] = React.useState(false);

  // History state
  const [page, setPage] = React.useState(0);
  const [lightboxLog, setLightboxLog] = React.useState<BroadcastLogDto | null>(null);

  const coursesQuery = useQuery({
    queryKey: queryKeys.courses({ status: 'ACTIVE' }),
    queryFn: () => coursesApi.list({ status: 'ACTIVE' }).then((r) => r.data),
  });

  const logsQuery = useQuery({
    queryKey: queryKeys.broadcastLogs(page, 20),
    queryFn: () => notificationsApi.broadcastLogs(page, 20).then((r) => r.data),
    enabled: tab === 'history',
  });

  const courses = coursesQuery.data ?? [];
  const selectedCourse = courses.find((c) => String(c.id) === courseId);
  const activeTarget = TARGETS.find((t) => t.id === target)!;
  const canSend =
    title.trim().length > 0 && (target !== 'COURSE' || Boolean(selectedCourse));

  React.useEffect(() => {
    if (coursesQuery.isLoading) return;
    if (courseId && !courses.some((c) => String(c.id) === courseId)) {
      setCourseId('');
    }
  }, [coursesQuery.isLoading, courses, courseId]);

  const handleSend = async () => {
    setSending(true);
    try {
      let res;
      if (image) {
        const fd = new FormData();
        fd.append('title', title.trim());
        if (content.trim()) fd.append('content', content.trim());
        fd.append('target', target);
        if (target === 'COURSE') fd.append('courseId', courseId);
        fd.append('image', image);
        res = await notificationsApi.broadcast(fd);
      } else {
        res = await notificationsApi.broadcast({
          title: title.trim(),
          content: content.trim(),
          target,
          courseId: target === 'COURSE' ? Number(courseId) : undefined,
        });
      }
      const recipients = (res.data as { recipients?: number } | null)?.recipients ?? 0;
      toast.success(`Đã gửi thông báo đến ${recipients} người nhận`);
      setConfirmOpen(false);
      setTitle('');
      setContent('');
      setImage(null);
      void qc.invalidateQueries({ queryKey: ['admin', 'broadcasts'] });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể gửi thông báo');
    } finally {
      setSending(false);
    }
  };

  const logColumns: DataColumn<BroadcastLogDto>[] = [
    {
      key: 'title',
      header: 'Thông báo',
      cell: (b) => (
        <div className="max-w-xs space-y-0.5">
          <div className="font-semibold text-foreground">{b.title}</div>
          {b.content && (
            <p className="line-clamp-2 text-xs text-muted-foreground">{b.content}</p>
          )}
        </div>
      ),
    },
    {
      key: 'target',
      header: 'Đối tượng',
      cell: (b) => (
        <div className="space-y-0.5">
          <StatusBadge
            status="INFO"
            label={TARGET_BADGE_MAP[b.target] ?? b.target}
            tone="info"
          />
          {b.courseName && (
            <div className="text-xs text-muted-foreground">{b.courseName}</div>
          )}
        </div>
      ),
    },
    {
      key: 'image',
      header: 'Ảnh đính kèm',
      cell: (b) =>
        b.imageUrl ? (
          <button
            type="button"
            onClick={() => setLightboxLog(b)}
            className="group relative inline-flex items-center gap-2 rounded-md border border-border p-1 hover:bg-accent cursor-pointer"
          >
            <img
              src={b.imageUrl}
              alt={b.title}
              className="h-10 w-14 rounded-sm object-contain bg-muted"
            />
            {b.imageWidth && b.imageHeight && (
              <span className="text-[11px] text-muted-foreground tabular-nums">
                {b.imageWidth}×{b.imageHeight}
              </span>
            )}
          </button>
        ) : (
          <span className="text-xs text-muted-foreground">—</span>
        ),
    },
    {
      key: 'recipients',
      header: 'Người nhận',
      headerClassName: 'text-center',
      className: 'text-center font-bold tabular-nums',
      cell: (b) => b.recipientCount,
    },
    {
      key: 'sender',
      header: 'Người gửi',
      cell: (b) => (
        <span className="text-xs text-muted-foreground">{b.sentByName || 'Quản trị viên'}</span>
      ),
    },
    {
      key: 'createdAt',
      header: 'Thời gian gửi',
      cell: (b) => (
        <DateText value={b.createdAt} mode="datetime" className="text-xs text-muted-foreground" />
      ),
    },
  ];

  const logsPage = logsQuery.data;
  const totalPages = logsPage?.totalPages ?? 0;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Truyền thông & Thông báo"
        description="Gửi thông báo đẩy (FCM) kèm ảnh chuẩn tỷ lệ điện thoại và xem lại lịch sử đã phát."
      />

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList>
          <TabsTrigger value="compose">
            <Megaphone className="mr-1.5 h-4 w-4" aria-hidden="true" />
            Gửi thông báo mới
          </TabsTrigger>
          <TabsTrigger value="history">
            <History className="mr-1.5 h-4 w-4" aria-hidden="true" />
            Lịch sử đã gửi
          </TabsTrigger>
        </TabsList>

        <TabsContent value="compose">
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <Card className="lg:col-span-7">
              <CardHeader>
                <CardTitle>Soạn nội dung thông báo</CardTitle>
                <CardDescription>
                  Ảnh tải lên sẽ được chuẩn hóa EXIF và giữ nguyên tỷ lệ hiển thị trên Android.
                </CardDescription>
              </CardHeader>
              <CardContent className="space-y-5">
                <div className="space-y-2">
                  <Label>Đối tượng nhận</Label>
                  <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-4">
                    {TARGETS.map((t) => {
                      const Icon = t.icon;
                      const active = target === t.id;
                      return (
                        <button
                          key={t.id}
                          type="button"
                          onClick={() => setTarget(t.id)}
                          className={cn(
                            'flex flex-col items-center gap-1.5 rounded-md border p-3 text-xs font-semibold transition-colors cursor-pointer',
                            active
                              ? 'border-primary bg-primary text-primary-foreground'
                              : 'border-border bg-card text-foreground hover:bg-accent'
                          )}
                        >
                          <Icon className="h-4 w-4" aria-hidden="true" />
                          <span>{t.label}</span>
                        </button>
                      );
                    })}
                  </div>
                  <p className="text-xs text-muted-foreground">{activeTarget.hint}</p>
                </div>

                {target === 'COURSE' && (
                  <div className="space-y-1.5">
                    <Label>Chọn lớp học *</Label>
                    <Select value={courseId} onValueChange={setCourseId}>
                      <SelectTrigger>
                        <SelectValue placeholder="-- Chọn lớp học --" />
                      </SelectTrigger>
                      <SelectContent>
                        {courses.map((c) => (
                          <SelectItem key={c.id} value={String(c.id)}>
                            {c.courseName} ({c.studentCount} HV)
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                )}

                <div className="space-y-1.5">
                  <Label htmlFor="bc-title">Tiêu đề * (tối đa 200 ký tự)</Label>
                  <Input
                    id="bc-title"
                    maxLength={200}
                    value={title}
                    onChange={(e) => setTitle(e.target.value)}
                    placeholder="Ví dụ: Thông báo lịch nghỉ lễ Quốc khánh"
                  />
                </div>

                <div className="space-y-1.5">
                  <div className="flex items-center justify-between">
                    <Label htmlFor="bc-content">Nội dung</Label>
                    <span className="text-xs text-muted-foreground tabular-nums">
                      {content.length}/2000
                    </span>
                  </div>
                  <Textarea
                    id="bc-content"
                    rows={5}
                    maxLength={2000}
                    value={content}
                    onChange={(e) => setContent(e.target.value)}
                    placeholder="Nhập nội dung chi tiết thông báo..."
                  />
                </div>

                <div className="space-y-2">
                  <div className="flex items-center justify-between">
                    <Label>Ảnh đính kèm (tùy chọn, PNG/JPG/WEBP ≤ 5 MB)</Label>
                    {image && (
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        className="h-auto px-2 py-1 text-xs text-destructive"
                        onClick={() => setImage(null)}
                      >
                        <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                        Gỡ ảnh
                      </Button>
                    )}
                  </div>
                  <FileDropzone
                    accept="image/png,image/jpeg,image/webp"
                    maxSizeMB={5}
                    onFiles={(files) => setImage(files[0] ?? null)}
                    title={image ? image.name : 'Kéo thả hoặc bấm để chọn ảnh đính kèm'}
                    hint="PNG, JPG, WEBP · Tối đa 5 MB · Xem trước chuẩn 360px bên cạnh"
                  />
                </div>

                <div className="flex justify-end pt-2">
                  <Button
                    type="button"
                    disabled={!canSend || sending}
                    onClick={() => setConfirmOpen(true)}
                  >
                    {sending ? (
                      <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                    ) : (
                      <Send className="h-4 w-4" aria-hidden="true" />
                    )}
                    Gửi thông báo
                  </Button>
                </div>
              </CardContent>
            </Card>

            <div className="lg:col-span-5">
              <div className="sticky top-20 space-y-3">
                <div className="text-xs font-semibold uppercase tracking-wider text-muted-foreground text-center">
                  Xem trước hiển thị trên Android (fitCenter)
                </div>
                <PhoneImagePreview
                  file={image}
                  title={title.trim() || 'Tiêu đề thông báo'}
                  subtitle={content.trim() || 'Nội dung thông báo sẽ hiển thị tại đây.'}
                  emptyText="Chưa đính kèm ảnh (không cắt mép nếu có ảnh)"
                />
              </div>
            </div>
          </div>
        </TabsContent>

        <TabsContent value="history" className="space-y-4">
          {logsQuery.isError ? (
            <ErrorState
              message={logsQuery.error.message}
              onRetry={() => void logsQuery.refetch()}
            />
          ) : (
            <>
              <DataTable
                data={logsPage?.content ?? []}
                columns={logColumns}
                rowKey={(b) => b.id}
                loading={logsQuery.isLoading}
                stickyFirstCol
                emptyTitle="Chưa có lịch sử gửi thông báo"
                emptyDescription="Các thông báo phát từ Web Admin sẽ được lưu nhật ký tại đây."
              />

              {totalPages > 1 && (
                <Pagination>
                  <PaginationContent>
                    <PaginationItem>
                      <PaginationPrevious
                        disabled={page === 0}
                        onClick={() => setPage((p) => Math.max(0, p - 1))}
                      />
                    </PaginationItem>
                    {Array.from({ length: totalPages }).map((_, idx) => (
                      <PaginationItem key={idx}>
                        <PaginationLink isActive={idx === page} onClick={() => setPage(idx)}>
                          {idx + 1}
                        </PaginationLink>
                      </PaginationItem>
                    ))}
                    <PaginationItem>
                      <PaginationNext
                        disabled={page >= totalPages - 1}
                        onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
                      />
                    </PaginationItem>
                  </PaginationContent>
                </Pagination>
              )}
            </>
          )}
        </TabsContent>
      </Tabs>

      <ConfirmDialog
        open={confirmOpen}
        onOpenChange={setConfirmOpen}
        title="Xác nhận gửi thông báo"
        description={
          target === 'ALL'
            ? `Cảnh báo: Bạn sắp gửi thông báo "${title}" tới TOÀN TRUNG TÂM${image ? ' kèm 1 ảnh' : ''}. Thao tác này không thể thu hồi.`
            : target === 'COURSE'
              ? `Gửi thông báo "${title}" tới lớp ${selectedCourse?.courseName ?? 'đã chọn'}${image ? ' kèm 1 ảnh' : ''}?`
              : `Gửi thông báo "${title}" tới ${activeTarget.label.toLowerCase()}${image ? ' kèm 1 ảnh' : ''}?`
        }
        confirmLabel="Gửi ngay"
        loading={sending}
        onConfirm={handleSend}
      />

      <Dialog open={Boolean(lightboxLog)} onOpenChange={(open) => !open && setLightboxLog(null)}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>{lightboxLog?.title}</DialogTitle>
          </DialogHeader>
          {lightboxLog && (
            <div className="mt-3">
              <PhoneImagePreview
                src={lightboxLog.imageUrl}
                title={lightboxLog.title}
                subtitle={lightboxLog.content ?? undefined}
                width={lightboxLog.imageWidth}
                height={lightboxLog.imageHeight}
              />
            </div>
          )}
        </DialogContent>
      </Dialog>
    </div>
  );
}
