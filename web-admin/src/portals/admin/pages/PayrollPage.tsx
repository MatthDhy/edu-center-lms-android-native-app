import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Banknote,
  Calculator,
  CheckCircle2,
  Clock,
  Eye,
  RefreshCw,
  Save,
} from 'lucide-react';
import { toast } from 'sonner';
import { payrollApi } from '@/api/endpoints/payroll';
import { queryKeys } from '@/api/query-keys';
import type { PayrollTeacherTotalDto } from '@/api/types';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { DataTable, type DataColumn } from '@/components/shared/DataTable';
import { DateText } from '@/components/shared/DateText';
import { ErrorState } from '@/components/shared/ErrorState';
import { MoneyText } from '@/components/shared/MoneyText';
import { PageHeader } from '@/components/shared/PageHeader';
import { StatCard } from '@/components/shared/StatCard';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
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
import { fmtMoney } from '@/lib/format';
import { currentMonth } from '@/lib/month';

export function PayrollPage() {
  const qc = useQueryClient();
  const [month, setMonth] = React.useState(currentMonth());
  const [rateEdits, setRateEdits] = React.useState<Record<number, string>>({});
  const [savingRateId, setSavingRateId] = React.useState<number | null>(null);
  const [drawerTeacher, setDrawerTeacher] = React.useState<PayrollTeacherTotalDto | null>(null);
  const [approveOpen, setApproveOpen] = React.useState(false);
  const [busy, setBusy] = React.useState(false);

  const periodQuery = useQuery({
    queryKey: queryKeys.payrollPeriod(month),
    queryFn: () => payrollApi.view(month).then((r) => r.data),
  });

  const ratesQuery = useQuery({
    queryKey: queryKeys.payrollRates,
    queryFn: () => payrollApi.rates().then((r) => r.data),
  });

  const itemsQuery = useQuery({
    queryKey: queryKeys.payrollItems(month, drawerTeacher?.teacherId),
    queryFn: () => payrollApi.items(month, drawerTeacher!.teacherId).then((r) => r.data),
    enabled: Boolean(drawerTeacher),
  });

  const invalidatePayroll = () => {
    void qc.invalidateQueries({ queryKey: ['admin', 'payroll'] });
  };

  const period = periodQuery.data;
  const rates = ratesQuery.data ?? [];
  const approved = period?.status === 'APPROVED';
  const totalHours =
    Math.round((period?.teachers ?? []).reduce((s, t) => s + t.hours, 0) * 10) / 10;

  const handleSaveRate = async (teacherId: number, fullName: string) => {
    const raw = rateEdits[teacherId];
    if (!raw || Number(raw) < 0) return;
    setSavingRateId(teacherId);
    try {
      await payrollApi.setRate(teacherId, { hourlyRate: Number(raw) });
      toast.success(`Đã cập nhật đơn giá cho ${fullName}`);
      setRateEdits((prev) => {
        const next = { ...prev };
        delete next[teacherId];
        return next;
      });
      invalidatePayroll();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể lưu đơn giá');
    } finally {
      setSavingRateId(null);
    }
  };

  const handleGenerate = async () => {
    setBusy(true);
    try {
      const res = await payrollApi.generate(month);
      const r = res.data;
      toast.success(
        `Đã tính ${r.items} buổi dạy${r.skippedNoRate > 0 ? ` (${r.skippedNoRate} buổi bỏ qua do chưa có đơn giá)` : ''}`
      );
      invalidatePayroll();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể tính bảng lương');
    } finally {
      setBusy(false);
    }
  };

  const handleApprove = async () => {
    if (!period?.periodId) return;
    setBusy(true);
    try {
      await payrollApi.approve(period.periodId);
      toast.success('Đã duyệt bảng lương và thông báo cho giảng viên');
      setApproveOpen(false);
      invalidatePayroll();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không thể duyệt bảng lương');
    } finally {
      setBusy(false);
    }
  };

  const teacherColumns: DataColumn<PayrollTeacherTotalDto>[] = [
    {
      key: 'teacher',
      header: 'Giảng viên',
      cell: (t) => <span className="font-semibold text-foreground">{t.fullName}</span>,
    },
    {
      key: 'lessons',
      header: 'Số buổi dạy',
      headerClassName: 'text-right',
      className: 'text-right tabular-nums',
      cell: (t) => t.lessons,
    },
    {
      key: 'hours',
      header: 'Tổng giờ',
      headerClassName: 'text-right',
      className: 'text-right tabular-nums',
      cell: (t) => `${t.hours} giờ`,
    },
    {
      key: 'amount',
      header: 'Thành tiền',
      headerClassName: 'text-right',
      className: 'text-right font-bold',
      cell: (t) => <MoneyText amount={t.amount} />,
    },
    {
      key: 'actions',
      header: <span className="sr-only">Chi tiết</span>,
      headerClassName: 'text-right',
      className: 'text-right',
      cell: (t) => (
        <Button variant="outline" size="sm" onClick={() => setDrawerTeacher(t)}>
          <Eye className="h-4 w-4" aria-hidden="true" />
          Xem chi tiết ca dạy
        </Button>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Bảng lương Giảng viên"
        description="Thiết lập đơn giá theo giờ, tổng hợp lương theo buổi đã điểm danh và duyệt kỳ lương tháng."
        actions={
          <>
            <div className="flex items-center gap-2">
              <Label htmlFor="payroll-month" className="sr-only">
                Chọn tháng
              </Label>
              <Input
                id="payroll-month"
                type="month"
                value={month}
                onChange={(e) => e.target.value && setMonth(e.target.value)}
                className="w-40"
              />
            </div>
            <Button
              variant="outline"
              size="icon"
              aria-label="Làm mới bảng lương"
              onClick={invalidatePayroll}
            >
              <RefreshCw
                className={`h-4 w-4 ${periodQuery.isFetching ? 'animate-spin' : ''}`}
                aria-hidden="true"
              />
            </Button>
            <Button
              variant="outline"
              size="sm"
              disabled={approved || busy}
              onClick={() => void handleGenerate()}
            >
              <Calculator className="h-4 w-4" aria-hidden="true" />
              Tính bảng lương tháng
            </Button>
            <Button
              size="sm"
              disabled={!period?.periodId || approved || (period?.teachers.length ?? 0) === 0}
              onClick={() => setApproveOpen(true)}
            >
              <CheckCircle2 className="h-4 w-4" aria-hidden="true" />
              Duyệt kỳ lương
            </Button>
          </>
        }
      />

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <StatCard
          label={`Tổng lương tháng ${month}`}
          value={<MoneyText amount={period?.total ?? 0} />}
          icon={Banknote}
          loading={periodQuery.isLoading}
        />
        <StatCard
          label="Giảng viên có ca dạy"
          value={period?.teachers.length ?? 0}
          icon={Calculator}
          loading={periodQuery.isLoading}
        />
        <StatCard
          label="Tổng giờ dạy"
          value={`${totalHours} giờ`}
          hint={
            period?.status === 'APPROVED' ? (
              <StatusBadge status="APPROVED" />
            ) : period?.status === 'DRAFT' ? (
              <StatusBadge status="DRAFT" />
            ) : (
              'Chưa tính kỳ lương'
            )
          }
          icon={Clock}
          loading={periodQuery.isLoading}
        />
      </div>

      {periodQuery.isError ? (
        <ErrorState
          message={periodQuery.error.message}
          onRetry={() => void periodQuery.refetch()}
        />
      ) : (
        <DataTable
          data={period?.teachers ?? []}
          columns={teacherColumns}
          rowKey={(t) => t.teacherId}
          loading={periodQuery.isLoading}
          stickyFirstCol
          stickyLastCol
          emptyTitle={`Chưa có bảng lương tháng ${month}`}
          emptyDescription="Đặt đơn giá cho giảng viên bên dưới rồi bấm Tính bảng lương tháng."
        />
      )}

      <Card>
        <CardHeader>
          <CardTitle>Đặt đơn giá / giờ cho Giảng viên</CardTitle>
          <CardDescription>
            Đơn giá mới có hiệu lực từ hôm nay; các buổi dạy trước đó giữ nguyên đơn giá tại ngày dạy.
          </CardDescription>
        </CardHeader>
        <CardContent>
          {ratesQuery.isLoading ? (
            <Skeleton className="h-32 w-full" />
          ) : rates.length === 0 ? (
            <p className="py-6 text-center text-sm text-muted-foreground">
              Chưa có giảng viên nào đang hoạt động.
            </p>
          ) : (
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Giảng viên</TableHead>
                  <TableHead>Đơn giá hiện tại</TableHead>
                  <TableHead>Cập nhật đơn giá (VNĐ / giờ)</TableHead>
                  <TableHead className="text-right">Lưu</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {rates.map((r) => (
                  <TableRow key={r.teacherId}>
                    <TableCell>
                      <div className="font-medium">{r.fullName}</div>
                      <div className="text-xs text-muted-foreground">{r.email}</div>
                    </TableCell>
                    <TableCell className="font-semibold tabular-nums">
                      {r.hourlyRate != null ? <MoneyText amount={r.hourlyRate} /> : 'Chưa đặt'}
                    </TableCell>
                    <TableCell className="w-56">
                      <Input
                        type="number"
                        min={0}
                        step={10000}
                        placeholder={r.hourlyRate != null ? String(r.hourlyRate) : '250000'}
                        value={rateEdits[r.teacherId] ?? ''}
                        onChange={(e) =>
                          setRateEdits((prev) => ({ ...prev, [r.teacherId]: e.target.value }))
                        }
                      />
                    </TableCell>
                    <TableCell className="text-right">
                      <Button
                        size="sm"
                        disabled={!rateEdits[r.teacherId] || savingRateId === r.teacherId}
                        onClick={() => void handleSaveRate(r.teacherId, r.fullName)}
                      >
                        <Save className="h-4 w-4" aria-hidden="true" />
                        Lưu đơn giá
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          )}
        </CardContent>
      </Card>

      {/* Teacher session details Drawer */}
      <Sheet open={Boolean(drawerTeacher)} onOpenChange={(open) => !open && setDrawerTeacher(null)}>
        <SheetContent side="right" className="max-w-2xl overflow-y-auto">
          <SheetHeader>
            <SheetTitle>Chi tiết ca dạy: {drawerTeacher?.fullName}</SheetTitle>
            <SheetDescription>
              Tháng {month} · Tổng {drawerTeacher?.lessons ?? 0} buổi · {drawerTeacher?.hours ?? 0}{' '}
              giờ · {fmtMoney(drawerTeacher?.amount ?? 0)}
            </SheetDescription>
          </SheetHeader>

          <div className="mt-6">
            {itemsQuery.isLoading ? (
              <Skeleton className="h-48 w-full" />
            ) : itemsQuery.isError ? (
              <ErrorState
                message={itemsQuery.error.message}
                onRetry={() => void itemsQuery.refetch()}
              />
            ) : (
              <div className="rounded-md border border-border overflow-hidden">
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>Ngày</TableHead>
                      <TableHead>Buổi dạy</TableHead>
                      <TableHead className="text-right">Giờ</TableHead>
                      <TableHead className="text-right">Đơn giá</TableHead>
                      <TableHead className="text-right">Thành tiền</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {(itemsQuery.data ?? []).map((item) => (
                      <TableRow key={item.id}>
                        <TableCell>
                          <DateText value={item.workDate} />
                        </TableCell>
                        <TableCell className="text-xs">{item.description}</TableCell>
                        <TableCell className="text-right tabular-nums">{item.hours}</TableCell>
                        <TableCell className="text-right">
                          <MoneyText amount={item.rate} />
                        </TableCell>
                        <TableCell className="text-right font-semibold">
                          <MoneyText amount={item.amount} />
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </div>
            )}
          </div>
        </SheetContent>
      </Sheet>

      <ConfirmDialog
        open={approveOpen}
        onOpenChange={setApproveOpen}
        title="Duyệt kỳ lương tháng"
        description={`Duyệt bảng lương tháng ${month} với tổng chi ${fmtMoney(period?.total ?? 0)}? Sau khi duyệt không thể tính lại và giảng viên sẽ xem được phiếu lương.`}
        confirmLabel="Duyệt kỳ lương"
        loading={busy}
        onConfirm={handleApprove}
      />
    </div>
  );
}
