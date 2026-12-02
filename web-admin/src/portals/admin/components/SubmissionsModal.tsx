import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import { ExternalLink } from 'lucide-react';
import { assessmentsApi } from '@/api/endpoints/assessments';
import { queryKeys } from '@/api/query-keys';
import { DateText } from '@/components/shared/DateText';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { StatusBadge } from '@/components/shared/StatusBadge';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Skeleton } from '@/components/ui/skeleton';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';

interface SubmissionsModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  assignmentId: number | null;
}

export function SubmissionsModal({ open, onOpenChange, assignmentId }: SubmissionsModalProps) {
  const [tab, setTab] = React.useState('submitted');

  React.useEffect(() => {
    if (open) setTab('submitted');
  }, [open, assignmentId]);

  const query = useQuery({
    queryKey: queryKeys.assignmentSubmissions(assignmentId ?? 0),
    queryFn: () => assessmentsApi.submissions(assignmentId!).then((r) => r.data),
    enabled: open && Boolean(assignmentId),
  });

  const data = query.data;
  const submitted = data?.submitted ?? [];
  const notSubmitted = data?.notSubmitted ?? [];

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-3xl max-h-[85vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>
            {data ? `Bài nộp: ${data.assignment.title}` : 'Chi tiết bài nộp'}
          </DialogTitle>
          <DialogDescription>
            Chế độ chỉ đọc cho Quản trị viên — Giảng viên chấm bài trên Cổng Giảng viên hoặc Android.
          </DialogDescription>
        </DialogHeader>

        {query.isLoading ? (
          <div className="mt-4 space-y-2">
            <Skeleton className="h-10 w-60" />
            <Skeleton className="h-40 w-full" />
          </div>
        ) : query.isError ? (
          <ErrorState message={query.error.message} onRetry={() => void query.refetch()} />
        ) : data ? (
          <Tabs value={tab} onValueChange={setTab} className="mt-4">
            <TabsList>
              <TabsTrigger value="submitted">
                Đã nộp (<span className="tabular-nums">{submitted.length}</span>)
              </TabsTrigger>
              <TabsTrigger value="pending">
                Chưa nộp (<span className="tabular-nums">{notSubmitted.length}</span>)
              </TabsTrigger>
            </TabsList>

            <TabsContent value="submitted">
              {submitted.length === 0 ? (
                <EmptyState title="Chưa có học viên nào nộp bài" className="py-8" />
              ) : (
                <div className="rounded-md border border-border overflow-hidden">
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>Học viên</TableHead>
                        <TableHead>Nộp lúc</TableHead>
                        <TableHead>Điểm</TableHead>
                        <TableHead className="text-right">Tệp bài làm</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {submitted.map((s) => (
                        <TableRow key={s.id}>
                          <TableCell>
                            <div className="font-medium">{s.studentName}</div>
                            <div className="text-xs text-muted-foreground">{s.studentEmail}</div>
                          </TableCell>
                          <TableCell className="text-xs">
                            <DateText value={s.submittedAt} mode="datetime" />
                            {s.late && (
                              <StatusBadge
                                status="LATE"
                                label="Nộp muộn"
                                tone="danger"
                                className="ml-2"
                              />
                            )}
                          </TableCell>
                          <TableCell className="tabular-nums">
                            {s.score == null ? (
                              <StatusBadge status="PENDING" label="Chưa chấm" tone="warning" />
                            ) : (
                              <span className="font-semibold">
                                {s.score} / {data.assignment.maxScore ?? 10}
                              </span>
                            )}
                          </TableCell>
                          <TableCell className="text-right">
                            {s.fileUrl ? (
                              <a
                                href={s.fileUrl}
                                target="_blank"
                                rel="noreferrer"
                                className="inline-flex items-center gap-1 text-xs font-medium text-foreground underline-offset-4 hover:underline"
                              >
                                Mở tệp
                                <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
                              </a>
                            ) : (
                              '—'
                            )}
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </div>
              )}
            </TabsContent>

            <TabsContent value="pending">
              {notSubmitted.length === 0 ? (
                <EmptyState title="Tất cả học viên đã nộp bài" className="py-8" />
              ) : (
                <div className="divide-y divide-border rounded-md border border-border">
                  {notSubmitted.map((s) => (
                    <div key={s.id} className="px-4 py-2.5 text-sm">
                      <div className="font-medium">{s.fullName}</div>
                      <div className="text-xs text-muted-foreground">
                        {s.email}
                        {s.phone ? ` · ${s.phone}` : ''}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </TabsContent>
          </Tabs>
        ) : null}
      </DialogContent>
    </Dialog>
  );
}
