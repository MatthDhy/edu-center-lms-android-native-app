import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AlertTriangle,
  Banknote,
  Bell,
  CheckCircle2,
  EyeOff,
  Link2,
  Percent,
  Plus,
  ReceiptText,
  RefreshCw,
  Search,
  Trash2,
  TrendingUp,
  Wallet,
  Zap,
} from 'lucide-react';
import { useSearchParams } from 'react-router-dom';
import { Bar, BarChart, CartesianGrid, Cell, XAxis, YAxis } from 'recharts';
import { toast } from 'sonner';
import { coursesApi } from '@/api/endpoints/courses';
import { financeApi } from '@/api/endpoints/finance';
import { queryKeys } from '@/api/query-keys';
import type { BillDto, BillStatus, UnmatchedStatus, UnmatchedTxnDto } from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { DataTable, type DataColumn } from '@/components/shared/DataTable';
import { DateText } from '@/components/shared/DateText';
import { EmptyState } from '@/components/shared/EmptyState';
import { ErrorState } from '@/components/shared/ErrorState';
import { MoneyText } from '@/components/shared/MoneyText';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatCard } from '@/components/shared/StatCard';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import {
  ChartContainer,
  ChartTooltip,
  ChartTooltipContent,
  type ChartConfig,
} from '@/components/ui/chart';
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
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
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
import { Textarea } from '@/components/ui/textarea';
import { fmtMoney } from '@/lib/format';
import { currentMonth, formatShortMonth, shortMoney } from '@/lib/month';
import { CreateBillsModal } from '../components/CreateBillsModal';
import { ReceiptModal } from '../components/ReceiptModal';
import { ResolveUnmatchedModal } from '../components/ResolveUnmatchedModal';

const chartConfig: ChartConfig = {
  amount: { label: 'Doanh thu', color: '#18181B' },
};

export function FinancePage() {
  const qc = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const initialTab = searchParams.get('tab') || 'overview';

  const [tab, setTab] = React.useState(initialTab);
  const [month, setMonth] = React.useState(currentMonth());

  // Overview drawer
  const [drawerCourseId, setDrawerCourseId] = React.useState<number | null>(null);

  // Bills filters & modals
  const [billStatus, setBillStatus] = React.useState<'ALL' | BillStatus>('ALL');
  const [billCourseId, setBillCourseId] = React.useState('ALL');
  const [billSearchInput, setBillSearchInput] = React.useState('');
  const [billSearch, setBillSearch] = React.useState('');

  const [createBillsModal, setCreateBillsModal] = React.useState<{
    open: boolean;
    courseId?: number | null;
  }>({ open: false, courseId: null });
  const [remindOpen, setRemindOpen] = React.useState(false);
  const [cashTarget, setCashTarget] = React.useState<BillDto | null>(null);
  const [deleteTarget, setDeleteTarget] = React.useState<BillDto | null>(null);
  const [simTarget, setSimTarget] = React.useState<BillDto | null>(null);
  const [simAmount, setSimAmount] = React.useState('');
  const [receiptPaymentId, setReceiptPaymentId] = React.useState<number | null>(null);

  // Unmatched filters & modals
  const [unmatchedStatus, setUnmatchedStatus] = React.useState<'ALL' | UnmatchedStatus>('PENDING');
  const [unmatchedPage, setUnmatchedPage] = React.useState(0);
  const [resolveTarget, setResolveTarget] = React.useState<UnmatchedTxnDto | null>(null);
  const [ignoreTarget, setIgnoreTarget] = React.useState<UnmatchedTxnDto | null>(null);
  const [ignoreNote, setIgnoreNote] = React.useState('');
  const [busy, setBusy] = React.useState(false);

  React.useEffect(() => {
    const paramTab = searchParams.get('tab');
    if (paramTab && ['overview', 'bills', 'unmatched'].includes(paramTab)) {
      setTab(paramTab);
    }
  }, [searchParams]);

  React.useEffect(() => {
    const t = setTimeout(() => setBillSearch(billSearchInput.trim()), 300);
    return () => clearTimeout(t);
  }, [billSearchInput]);

  React.useEffect(() => {
    if (simTarget) {
      setSimAmount(String(Math.max(0, simTarget.amount - simTarget.paid)));
    }
  }, [simTarget]);

  const handleTabChange = (next: string) => {
    setTab(next);
    setSearchParams(next === 'overview' ? {} : { tab: next });
  };

  const invalidateFinance = () => {
    void qc.invalidateQueries({ queryKey: ['admin', 'finance'] });
    void qc.invalidateQueries({ queryKey: ['admin', 'tuition'] });
  };

  const coursesQuery = useQuery({
    queryKey: queryKeys.courses({}),
    queryFn: () => coursesApi.list({}).then((r) => r.data),
  });

  const overviewQuery = useQuery({
    queryKey: queryKeys.financeOverview(month),
    queryFn: () => financeApi.overview(month).then((r) => r.data),
    enabled: tab === 'overview',
  });

  const courseDetailQuery = useQuery({
    queryKey: queryKeys.financeCourse(drawerCourseId ?? 0, month),
    queryFn: () => financeApi.courseDetail(drawerCourseId!, month).then((r) => r.data),
    enabled: Boolean(drawerCourseId),
  });

  const billParams = {
    status: billStatus === 'ALL' ? undefined : billStatus,
    courseId: billCourseId === 'ALL' ? undefined : Number(billCourseId),
    search: billSearch || undefined,
  };

  const billsQuery = useQuery({
    queryKey: queryKeys.tuitionBills(billParams),
    queryFn: () => financeApi.bills(billParams).then((r) => r.data),
    enabled: tab === 'bills',
  });

  const unmatchedParams = {
    status: unmatchedStatus === 'ALL' ? undefined : unmatchedStatus,
    page: unmatchedPage,
    size: 20,
  };

  const unmatchedQuery = useQuery({
    queryKey: queryKeys.unmatchedTxns(unmatchedParams),
    queryFn: () => financeApi.unmatched(unmatchedParams).then((r) => r.data),
    enabled: tab === 'unmatched',
  });

  const courses = coursesQuery.data ?? [];
  const ov = overviewQuery.data;

  React.useEffect(() => {
    if (coursesQuery.isLoading) return;
    if (billCourseId !== 'ALL' && !courses.some((c) => String(c.id) === billCourseId)) {
      setBillCourseId('ALL');
    }
  }, [coursesQuery.isLoading, courses, billCourseId]);

  const totalBilled = (ov?.courses ?? []).reduce((s, c) => s + c.billed, 0);
  const totalPaid = (ov?.courses ?? []).reduce((s, c) => s + c.paid, 0);
  const collectRate = totalBilled > 0 ? Math.round((totalPaid * 1000) / totalBilled) / 10 : 0;

  const monthlyData = (ov?.monthly ?? []).map((m) => ({
    rawMonth: m.month,
    label: formatShortMonth(m.month),
    amount: m.amount,
  }));

  const handleConfirmCash = async () => {
    if (!cashTarget) return;
    setBusy(true);
    try {
      await financeApi.confirmCash(cashTarget.id);
      toast.success('Đã xác nhận thu tiền mặt');
      setCashTarget(null);
      invalidateFinance();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể xác nhận tiền mặt');
    } finally {
      setBusy(false);
    }
  };

  const handleDeleteBill = async () => {
    if (!deleteTarget) return;
    setBusy(true);
    try {
      await financeApi.deleteBill(deleteTarget.id);
      toast.success('Đã xóa hóa đơn học phí');
      setDeleteTarget(null);
      invalidateFinance();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể xóa hóa đơn');
    } finally {
      setBusy(false);
    }
  };

  const handleSimulatePayment = async () => {
    if (!simTarget || !simAmount) return;
    setBusy(true);
    try {
      await financeApi.simulatePayment({
        transferContent: simTarget.transferContent,
        amount: Number(simAmount),
      });
      toast.success('Đã giả lập thanh toán chuyển khoản');
      setSimTarget(null);
      invalidateFinance();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể giả lập thanh toán');
    } finally {
      setBusy(false);
    }
  };

  const handleSendReminder = async () => {
    setBusy(true);
    try {
      const res = await financeApi.sendMonthlyReminder();
      const sent = (res.data as { sent?: number } | null)?.sent ?? 0;
      toast.success(`Đã gửi nhắc học phí cho ${sent} học viên`);
      setRemindOpen(false);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể gửi nhắc học phí');
    } finally {
      setBusy(false);
    }
  };

  const handleIgnoreUnmatched = async () => {
    if (!ignoreTarget) return;
    setBusy(true);
    try {
      await financeApi.ignoreUnmatched(ignoreTarget.id, {
        note: ignoreNote.trim() || undefined,
      });
      toast.success('Đã bỏ qua giao dịch');
      setIgnoreTarget(null);
      setIgnoreNote('');
      invalidateFinance();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể cập nhật giao dịch');
    } finally {
      setBusy(false);
    }
  };

  const billColumns: DataColumn<BillDto>[] = [
    {
      key: 'student',
      header: 'Học viên',
      cell: (b) => (
        <div className="min-w-[160px]">
          <div className="font-semibold text-foreground">{b.studentName}</div>
          <div className="text-xs text-muted-foreground">{b.studentEmail}</div>
        </div>
      ),
    },
    {
      key: 'course',
      header: 'Lớp / Khoản thu',
      cell: (b) => (
        <div className="min-w-[160px]">
          <div className="font-medium">{b.courseName}</div>
          <div className="text-xs text-muted-foreground">{b.title}</div>
        </div>
      ),
    },
    {
      key: 'amount',
      header: 'Phải thu',
      headerClassName: 'text-right',
      className: 'text-right font-semibold',
      cell: (b) => <MoneyText amount={b.amount} />,
    },
    {
      key: 'paid',
      header: 'Đã đóng',
      headerClassName: 'text-right',
      className: 'text-right',
      cell: (b) => (
        <div>
          <MoneyText amount={b.paid} className="font-medium text-[#067647]" />
          {b.paidAt && (
            <div className="text-[11px] text-muted-foreground">
              <DateText value={b.paidAt} mode="datetime" />
            </div>
          )}
        </div>
      ),
    },
    {
      key: 'dueDate',
      header: 'Hạn đóng',
      cell: (b) => <DateText value={b.dueDate} className="text-xs text-muted-foreground" />,
    },
    {
      key: 'status',
      header: 'Trạng thái',
      cell: (b) => <StatusBadge status={b.status} />,
    },
    {
      key: 'transferContent',
      header: 'Nội dung CK',
      cell: (b) => <code className="font-mono text-xs text-muted-foreground">{b.transferContent}</code>,
    },
    {
      key: 'actions',
      header: <span className="sr-only">Thao tác</span>,
      headerClassName: 'text-right',
      className: 'text-right',
      cell: (b) =>
        b.status === 'PAID' ? (
          b.paymentId ? (
            <Button
              variant="outline"
              size="sm"
              onClick={() => setReceiptPaymentId(b.paymentId)}
            >
              <ReceiptText className="h-4 w-4" aria-hidden="true" />
              Xem biên lai
            </Button>
          ) : (
            <span className="text-xs text-muted-foreground">Đã thanh toán</span>
          )
        ) : (
          <div className="inline-flex items-center justify-end gap-1.5">
            <Button
              variant="outline"
              size="sm"
              title="Xác nhận thu tiền mặt"
              onClick={() => setCashTarget(b)}
            >
              <CheckCircle2 className="h-4 w-4" aria-hidden="true" />
              Tiền mặt
            </Button>
            <Button
              variant="outline"
              size="sm"
              title="Giả lập chuyển khoản (test webhook)"
              onClick={() => setSimTarget(b)}
            >
              <Zap className="h-4 w-4" aria-hidden="true" />
              Giả lập CK
            </Button>
            <Button
              variant="destructive"
              size="icon"
              aria-label={`Xóa hóa đơn ${b.title}`}
              onClick={() => setDeleteTarget(b)}
            >
              <Trash2 className="h-4 w-4" aria-hidden="true" />
            </Button>
          </div>
        ),
    },
  ];

  const unmatchedColumns: DataColumn<UnmatchedTxnDto>[] = [
    {
      key: 'txn',
      header: 'Mã GD ngân hàng',
      cell: (t) => (
        <div>
          <code className="font-mono text-xs font-semibold">{t.bankTxnId || 'Không có mã'}</code>
          <div className="text-[11px] text-muted-foreground">
            <DateText value={t.createdAt} mode="datetime" />
          </div>
        </div>
      ),
    },
    {
      key: 'amount',
      header: 'Số tiền',
      headerClassName: 'text-right',
      className: 'text-right font-bold',
      cell: (t) => <MoneyText amount={t.amount} />,
    },
    {
      key: 'content',
      header: 'Nội dung chuyển khoản',
      cell: (t) => (
        <div className="max-w-xs text-xs break-words">{t.content || '—'}</div>
      ),
    },
    {
      key: 'reason',
      header: 'Lý do chưa khớp',
      cell: (t) => <code className="font-mono text-xs text-muted-foreground">{t.reason}</code>,
    },
    {
      key: 'status',
      header: 'Trạng thái',
      cell: (t) => (
        <div className="space-y-1">
          <StatusBadge status={t.status} />
          {t.note && <div className="text-[11px] text-muted-foreground">{t.note}</div>}
          {t.resolvedByName && (
            <div className="text-[11px] text-muted-foreground">Bởi {t.resolvedByName}</div>
          )}
        </div>
      ),
    },
    {
      key: 'actions',
      header: <span className="sr-only">Thao tác</span>,
      headerClassName: 'text-right',
      className: 'text-right',
      cell: (t) =>
        t.status === 'PENDING' ? (
          <div className="inline-flex items-center gap-1.5">
            <Button size="sm" onClick={() => setResolveTarget(t)}>
              <Link2 className="h-4 w-4" aria-hidden="true" />
              Đối soát gắn hóa đơn
            </Button>
            <Button
              variant="outline"
              size="sm"
              onClick={() => {
                setIgnoreNote('');
                setIgnoreTarget(t);
              }}
            >
              <EyeOff className="h-4 w-4" aria-hidden="true" />
              Bỏ qua
            </Button>
          </div>
        ) : (
          <span className="text-xs text-muted-foreground">
            {t.resolvedBillId ? `Bill #${t.resolvedBillId}` : 'Đã xử lý'}
          </span>
        ),
    },
  ];

  const unmatchedData = unmatchedQuery.data;
  const totalPages = unmatchedData?.totalPages ?? 0;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Học phí & Tài chính"
        description="Theo dõi doanh thu 12 tháng, quản lý hóa đơn học phí và đối soát giao dịch SePay chưa khớp."
        actions={
          <>
            <Button variant="outline" size="sm" onClick={() => setRemindOpen(true)}>
              <Bell className="h-4 w-4" aria-hidden="true" />
              Gửi nhắc học phí tháng
            </Button>
            <Button
              size="sm"
              onClick={() => setCreateBillsModal({ open: true, courseId: null })}
            >
              <Plus className="h-4 w-4" aria-hidden="true" />
              Tạo hóa đơn
            </Button>
          </>
        }
      />

      <Tabs value={tab} onValueChange={handleTabChange}>
        <TabsList>
          <TabsTrigger value="overview">Tổng quan</TabsTrigger>
          <TabsTrigger value="bills">Hóa đơn</TabsTrigger>
          <TabsTrigger value="unmatched">Giao dịch chưa khớp</TabsTrigger>
        </TabsList>

        {/* Tab 1: Tổng quan */}
        <TabsContent value="overview" className="space-y-6">
          <div className="flex flex-wrap items-center gap-3">
            <div className="flex items-center gap-2">
              <Label htmlFor="finance-month">Tháng</Label>
              <Input
                id="finance-month"
                type="month"
                value={month}
                onChange={(e) => e.target.value && setMonth(e.target.value)}
                className="w-44"
              />
            </div>
            <Button
              variant="outline"
              size="icon"
              aria-label="Làm mới số liệu tài chính"
              onClick={() => void overviewQuery.refetch()}
            >
              <RefreshCw
                className={`h-4 w-4 ${overviewQuery.isFetching ? 'animate-spin' : ''}`}
                aria-hidden="true"
              />
            </Button>
          </div>

          {overviewQuery.isError ? (
            <ErrorState
              message={overviewQuery.error.message}
              onRetry={() => void overviewQuery.refetch()}
            />
          ) : (
            <>
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
                <StatCard
                  label={`Doanh thu tháng ${month}`}
                  value={<MoneyText amount={ov?.revenueMonth} />}
                  hint={
                    ov
                      ? `VietQR ${fmtMoney(ov.revenueMonthVietQr)} · Tiền mặt ${fmtMoney(ov.revenueMonthCash)}`
                      : undefined
                  }
                  icon={TrendingUp}
                  loading={overviewQuery.isLoading}
                />
                <StatCard
                  label="Công nợ còn phải thu"
                  value={<MoneyText amount={ov?.outstandingTotal} />}
                  hint={ov ? `${ov.outstandingCount} khoản` : undefined}
                  icon={Wallet}
                  loading={overviewQuery.isLoading}
                />
                <StatCard
                  label="Nợ quá hạn"
                  value={<MoneyText amount={ov?.overdueTotal} />}
                  hint={ov ? `${ov.overdueCount} khoản quá hạn` : undefined}
                  icon={AlertTriangle}
                  loading={overviewQuery.isLoading}
                />
                <StatCard
                  label="Tỷ lệ đã thu (cộng dồn)"
                  value={`${collectRate}%`}
                  hint={`${fmtMoney(totalPaid)} / ${fmtMoney(totalBilled)}`}
                  icon={Percent}
                  loading={overviewQuery.isLoading}
                />
              </div>

              <Card>
                <CardHeader>
                  <CardTitle>Doanh thu 12 tháng gần nhất</CardTitle>
                  <CardDescription>
                    Tổng học phí đã thu theo ngày thanh toán. Cột đen đậm là tháng đang chọn ({formatShortMonth(ov?.month ?? month)}).
                  </CardDescription>
                </CardHeader>
                <CardContent>
                  {overviewQuery.isLoading ? (
                    <Skeleton className="h-[240px] w-full" />
                  ) : monthlyData.length === 0 ? (
                    <EmptyState title="Chưa có dữ liệu doanh thu" className="py-10" />
                  ) : (
                    <ChartContainer config={chartConfig} className="h-[240px]">
                      <BarChart data={monthlyData}>
                        <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#E4E4E7" />
                        <XAxis
                          dataKey="label"
                          tickLine={false}
                          axisLine={false}
                          tick={{ fill: '#71717A', fontSize: 11 }}
                        />
                        <YAxis
                          tickLine={false}
                          axisLine={false}
                          width={48}
                          tickFormatter={(v) => shortMoney(Number(v))}
                          tick={{ fill: '#71717A', fontSize: 11 }}
                        />
                        <ChartTooltip
                          content={<ChartTooltipContent valueFormatter={(v) => fmtMoney(v)} />}
                        />
                        <Bar dataKey="amount" radius={[4, 4, 0, 0]}>
                          {monthlyData.map((entry) => (
                            <Cell
                              key={entry.rawMonth}
                              fill={entry.rawMonth === ov?.month ? '#18181B' : '#D4D4D8'}
                            />
                          ))}
                        </Bar>
                      </BarChart>
                    </ChartContainer>
                  )}
                </CardContent>
              </Card>

              <Card>
                <CardHeader>
                  <CardTitle>Công nợ học phí theo lớp</CardTitle>
                  <CardDescription>
                    Bấm vào một lớp để mở bảng công nợ chi tiết từng học viên.
                  </CardDescription>
                </CardHeader>
                <CardContent>
                  {overviewQuery.isLoading ? (
                    <Skeleton className="h-44 w-full" />
                  ) : (ov?.courses ?? []).length === 0 ? (
                    <EmptyState title="Chưa có lớp học nào" className="py-8" />
                  ) : (
                    <Table>
                      <TableHeader>
                        <TableRow>
                          <TableHead>Lớp học</TableHead>
                          <TableHead className="text-center">Sĩ số</TableHead>
                          <TableHead>Đã thu / Phải thu</TableHead>
                          <TableHead>Tỷ lệ</TableHead>
                          <TableHead className="text-right">Còn nợ</TableHead>
                          <TableHead className="text-right">Quá hạn</TableHead>
                          <TableHead className="text-right">Thu tháng</TableHead>
                        </TableRow>
                      </TableHeader>
                      <TableBody>
                        {(ov?.courses ?? []).map((c) => (
                          <TableRow
                            key={c.courseId}
                            className="cursor-pointer"
                            onClick={() => setDrawerCourseId(c.courseId)}
                          >
                            <TableCell>
                              <div className="font-semibold">{c.courseName}</div>
                              <div className="text-xs text-muted-foreground">{c.teacherName}</div>
                            </TableCell>
                            <TableCell className="text-center font-semibold tabular-nums">
                              {c.studentCount}
                            </TableCell>
                            <TableCell className="tabular-nums text-xs">
                              <strong>{fmtMoney(c.paid)}</strong> / {fmtMoney(c.billed)}
                            </TableCell>
                            <TableCell className="min-w-[120px]">
                              <div className="flex items-center gap-2">
                                <div className="h-1.5 flex-1 overflow-hidden rounded-full bg-muted">
                                  <div
                                    className="h-full bg-primary"
                                    style={{ width: `${Math.min(100, c.collectionRate)}%` }}
                                  />
                                </div>
                                <span className="w-10 text-right text-xs font-semibold tabular-nums">
                                  {c.collectionRate}%
                                </span>
                              </div>
                            </TableCell>
                            <TableCell className="text-right font-medium text-[#B54708]">
                              <MoneyText amount={c.unpaid} />
                            </TableCell>
                            <TableCell className="text-right font-medium text-[#B42318]">
                              <MoneyText amount={c.overdue} />
                            </TableCell>
                            <TableCell className="text-right font-semibold">
                              <MoneyText amount={c.revenueInMonth} />
                            </TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  )}
                </CardContent>
              </Card>
            </>
          )}
        </TabsContent>

        {/* Tab 2: Hóa đơn */}
        <TabsContent value="bills" className="space-y-4">
          <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
            <div className="relative flex-1 max-w-sm">
              <Search
                className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground"
                aria-hidden="true"
              />
              <Input
                value={billSearchInput}
                onChange={(e) => setBillSearchInput(e.target.value)}
                placeholder="Tìm tên, email, nội dung CK..."
                className="pl-9"
              />
            </div>

            <div className="w-full sm:w-44">
              <Select
                value={billStatus}
                onValueChange={(v) => setBillStatus(v as 'ALL' | BillStatus)}
              >
                <SelectTrigger aria-label="Lọc trạng thái hóa đơn">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">Mọi trạng thái</SelectItem>
                  <SelectItem value="UNPAID">Chưa đóng</SelectItem>
                  <SelectItem value="OVERDUE">Quá hạn</SelectItem>
                  <SelectItem value="PAID">Đã đóng</SelectItem>
                </SelectContent>
              </Select>
            </div>

            <div className="w-full sm:w-56">
              <Select value={billCourseId} onValueChange={setBillCourseId}>
                <SelectTrigger aria-label="Lọc theo lớp">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">Mọi lớp học</SelectItem>
                  {courses.map((c) => (
                    <SelectItem key={c.id} value={String(c.id)}>
                      {c.courseName}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <Button
              variant="outline"
              size="icon"
              aria-label="Làm mới danh sách hóa đơn"
              onClick={() => void billsQuery.refetch()}
            >
              <RefreshCw
                className={`h-4 w-4 ${billsQuery.isFetching ? 'animate-spin' : ''}`}
                aria-hidden="true"
              />
            </Button>
          </div>

          {billsQuery.isError ? (
            <ErrorState
              message={billsQuery.error.message}
              onRetry={() => void billsQuery.refetch()}
            />
          ) : (
            <DataTable
              data={billsQuery.data ?? []}
              columns={billColumns}
              rowKey={(b) => b.id}
              loading={billsQuery.isLoading}
              stickyFirstCol
              stickyLastCol
              emptyTitle="Không có hóa đơn học phí nào"
              emptyDescription="Thử thay đổi bộ lọc hoặc bấm Tạo hóa đơn để phát hành khoản thu mới."
            />
          )}
        </TabsContent>

        {/* Tab 3: Giao dịch chưa khớp (SePay) */}
        <TabsContent value="unmatched" className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap gap-2">
              {(
                [
                  ['PENDING', 'Chờ đối soát'],
                  ['RESOLVED', 'Đã đối soát'],
                  ['IGNORED', 'Đã bỏ qua'],
                  ['ALL', 'Tất cả'],
                ] as const
              ).map(([val, label]) => (
                <Button
                  key={val}
                  variant={unmatchedStatus === val ? 'default' : 'outline'}
                  size="sm"
                  onClick={() => {
                    setUnmatchedStatus(val);
                    setUnmatchedPage(0);
                  }}
                >
                  {label}
                </Button>
              ))}
            </div>

            <Button
              variant="outline"
              size="icon"
              aria-label="Làm mới giao dịch chưa khớp"
              onClick={() => void unmatchedQuery.refetch()}
            >
              <RefreshCw
                className={`h-4 w-4 ${unmatchedQuery.isFetching ? 'animate-spin' : ''}`}
                aria-hidden="true"
              />
            </Button>
          </div>

          {unmatchedQuery.isError ? (
            <ErrorState
              message={unmatchedQuery.error.message}
              onRetry={() => void unmatchedQuery.refetch()}
            />
          ) : (
            <>
              <DataTable
                data={unmatchedData?.content ?? []}
                columns={unmatchedColumns}
                rowKey={(t) => t.id}
                loading={unmatchedQuery.isLoading}
                stickyFirstCol
                stickyLastCol
                emptyTitle="Không có giao dịch chưa khớp"
                emptyDescription="Mọi giao dịch SePay webhook đều đã được đối soát khớp hóa đơn."
              />

              {totalPages > 1 && (
                <Pagination>
                  <PaginationContent>
                    <PaginationItem>
                      <PaginationPrevious
                        disabled={unmatchedPage === 0}
                        onClick={() => setUnmatchedPage((p) => Math.max(0, p - 1))}
                      />
                    </PaginationItem>
                    {Array.from({ length: totalPages }).map((_, idx) => (
                      <PaginationItem key={idx}>
                        <PaginationLink
                          isActive={idx === unmatchedPage}
                          onClick={() => setUnmatchedPage(idx)}
                        >
                          {idx + 1}
                        </PaginationLink>
                      </PaginationItem>
                    ))}
                    <PaginationItem>
                      <PaginationNext
                        disabled={unmatchedPage >= totalPages - 1}
                        onClick={() => setUnmatchedPage((p) => Math.min(totalPages - 1, p + 1))}
                      />
                    </PaginationItem>
                  </PaginationContent>
                </Pagination>
              )}
            </>
          )}
        </TabsContent>
      </Tabs>

      {/* Course Finance Drawer */}
      <Sheet open={Boolean(drawerCourseId)} onOpenChange={(open) => !open && setDrawerCourseId(null)}>
        <SheetContent side="right" className="max-w-2xl overflow-y-auto">
          <SheetHeader>
            <SheetTitle className="flex items-center gap-2">
              <Banknote className="h-4 w-4" aria-hidden="true" />
              {courseDetailQuery.data
                ? `Học phí lớp ${courseDetailQuery.data.course.courseName}`
                : 'Chi tiết công nợ lớp'}
            </SheetTitle>
            <SheetDescription>
              Tình trạng đóng học phí của từng học viên trong lớp (tháng {month}).
            </SheetDescription>
          </SheetHeader>

          {courseDetailQuery.isLoading ? (
            <div className="mt-6 space-y-3">
              <Skeleton className="h-20 w-full" />
              <Skeleton className="h-48 w-full" />
            </div>
          ) : courseDetailQuery.isError ? (
            <div className="mt-6">
              <ErrorState
                message={courseDetailQuery.error.message}
                onRetry={() => void courseDetailQuery.refetch()}
              />
            </div>
          ) : courseDetailQuery.data ? (
            <div className="mt-6 space-y-5">
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
                {[
                  ['Phải thu', courseDetailQuery.data.course.billed],
                  ['Đã thu', courseDetailQuery.data.course.paid],
                  ['Còn nợ', courseDetailQuery.data.course.unpaid],
                  ['Quá hạn', courseDetailQuery.data.course.overdue],
                ].map(([label, amt]) => (
                  <div
                    key={String(label)}
                    className="rounded-md border border-border bg-muted/30 p-3 text-center"
                  >
                    <div className="text-xs text-muted-foreground">{label}</div>
                    <MoneyText
                      amount={Number(amt)}
                      className="mt-1 block font-heading text-sm font-bold"
                    />
                  </div>
                ))}
              </div>

              <div className="flex justify-end">
                <Button
                  size="sm"
                  onClick={() =>
                    setCreateBillsModal({
                      open: true,
                      courseId: courseDetailQuery.data!.course.courseId,
                    })
                  }
                >
                  <Plus className="h-4 w-4" aria-hidden="true" />
                  Tạo khoản thu cho lớp
                </Button>
              </div>

              <div className="rounded-md border border-border overflow-hidden">
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>Học viên</TableHead>
                      <TableHead className="text-right">Phải đóng</TableHead>
                      <TableHead className="text-right">Đã đóng</TableHead>
                      <TableHead className="text-right">Còn nợ</TableHead>
                      <TableHead>Trạng thái</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {courseDetailQuery.data.students.map((st) => (
                      <TableRow key={st.studentId}>
                        <TableCell>
                          <div className="font-medium">{st.fullName}</div>
                          <div className="text-xs text-muted-foreground">{st.email}</div>
                        </TableCell>
                        <TableCell className="text-right">
                          <MoneyText amount={st.billed} />
                        </TableCell>
                        <TableCell className="text-right text-[#067647]">
                          <MoneyText amount={st.paid} />
                        </TableCell>
                        <TableCell className="text-right font-semibold text-[#B42318]">
                          <MoneyText amount={st.debt} />
                        </TableCell>
                        <TableCell>
                          <StatusBadge status={st.status} />
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </div>
            </div>
          ) : null}
        </SheetContent>
      </Sheet>

      <CreateBillsModal
        open={createBillsModal.open}
        onOpenChange={(open) => setCreateBillsModal((p) => ({ ...p, open }))}
        courses={courses}
        defaultCourseId={createBillsModal.courseId}
        onSaved={invalidateFinance}
      />

      <ResolveUnmatchedModal
        open={Boolean(resolveTarget)}
        onOpenChange={(open) => !open && setResolveTarget(null)}
        txn={resolveTarget}
        onResolved={invalidateFinance}
      />

      <ReceiptModal
        open={Boolean(receiptPaymentId)}
        onOpenChange={(open) => !open && setReceiptPaymentId(null)}
        paymentId={receiptPaymentId}
      />

      {/* Ignore unmatched dialog */}
      <Dialog open={Boolean(ignoreTarget)} onOpenChange={(open) => !open && setIgnoreTarget(null)}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>Bỏ qua giao dịch chưa khớp</DialogTitle>
            <DialogDescription>
              Đánh dấu giao dịch này là IGNORED nếu là giao dịch test hoặc không thuộc học phí.
            </DialogDescription>
          </DialogHeader>
          <div className="mt-4 space-y-3">
            <div className="space-y-1.5">
              <Label htmlFor="ignore-note">Ghi chú (tùy chọn)</Label>
              <Textarea
                id="ignore-note"
                rows={2}
                value={ignoreNote}
                onChange={(e) => setIgnoreNote(e.target.value)}
                placeholder="Ví dụ: Giao dịch chuyển nhầm / test hệ thống"
              />
            </div>
            <DialogFooter>
              <Button variant="outline" onClick={() => setIgnoreTarget(null)}>
                Hủy
              </Button>
              <Button disabled={busy} onClick={() => void handleIgnoreUnmatched()}>
                Xác nhận bỏ qua
              </Button>
            </DialogFooter>
          </div>
        </DialogContent>
      </Dialog>

      {/* Simulate bank transfer dialog */}
      <Dialog open={Boolean(simTarget)} onOpenChange={(open) => !open && setSimTarget(null)}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>Giả lập chuyển khoản VietQR (Test)</DialogTitle>
            <DialogDescription>
              Mô phỏng SePay webhook báo có với nội dung{' '}
              <code className="font-mono font-bold">{simTarget?.transferContent}</code>.
            </DialogDescription>
          </DialogHeader>
          <div className="mt-4 space-y-4">
            <div className="space-y-1.5">
              <Label htmlFor="sim-amount">Số tiền (VNĐ)</Label>
              <Input
                id="sim-amount"
                type="number"
                min={0}
                value={simAmount}
                onChange={(e) => setSimAmount(e.target.value)}
              />
            </div>
            <DialogFooter>
              <Button variant="outline" onClick={() => setSimTarget(null)}>
                Hủy
              </Button>
              <Button
                disabled={busy || !simAmount}
                onClick={() => void handleSimulatePayment()}
              >
                Giả lập thanh toán
              </Button>
            </DialogFooter>
          </div>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(cashTarget)}
        onOpenChange={(open) => !open && setCashTarget(null)}
        title="Xác nhận thu tiền mặt"
        description={
          cashTarget
            ? `Xác nhận đã thu ${fmtMoney(cashTarget.amount - cashTarget.paid)} tiền mặt của ${cashTarget.studentName} (${cashTarget.title})?`
            : ''
        }
        confirmLabel="Đã thu đủ"
        loading={busy}
        onConfirm={handleConfirmCash}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title="Xóa hóa đơn học phí"
        description={
          deleteTarget
            ? `Xóa hóa đơn "${deleteTarget.title}" của ${deleteTarget.studentName}? Chỉ xóa được khi chưa phát sinh thanh toán.`
            : ''
        }
        confirmLabel="Xóa hóa đơn"
        variant="destructive"
        loading={busy}
        onConfirm={handleDeleteBill}
      />

      <ConfirmDialog
        open={remindOpen}
        onOpenChange={setRemindOpen}
        title="Gửi nhắc học phí tháng"
        description="Gửi thông báo nhắc học phí tháng hiện tại tới toàn bộ học viên đang học có công nợ?"
        confirmLabel="Gửi ngay"
        loading={busy}
        onConfirm={handleSendReminder}
      />
    </div>
  );
}
