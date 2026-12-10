import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import { AlertCircle, Check, Loader2, Search } from 'lucide-react';
import { toast } from 'sonner';
import { financeApi } from '@/api/endpoints/finance';
import { queryKeys } from '@/api/query-keys';
import type { UnmatchedTxnDto } from '@/api/types';
import { MoneyText } from '@/components/shared/MoneyText';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogBody,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/textarea';
import { cn } from '@/lib/cn';

interface ResolveUnmatchedModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  txn: UnmatchedTxnDto | null;
  onResolved?: () => void;
}

export function ResolveUnmatchedModal({
  open,
  onOpenChange,
  txn,
  onResolved,
}: ResolveUnmatchedModalProps) {
  const [search, setSearch] = React.useState('');
  const [selectedBillId, setSelectedBillId] = React.useState<number | null>(null);
  const [note, setNote] = React.useState('');
  const [loading, setLoading] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);

  React.useEffect(() => {
    if (!open) return;
    setSearch('');
    setSelectedBillId(null);
    setNote('');
    setError(null);
  }, [open, txn]);

  const billsQuery = useQuery({
    queryKey: queryKeys.tuitionBills({ search: search.trim() || undefined }),
    queryFn: () =>
      financeApi.bills({ search: search.trim() || undefined }).then((r) =>
        r.data.filter((b) => b.status !== 'PAID')
      ),
    enabled: open,
  });

  const handleResolve = async () => {
    if (!txn || !selectedBillId) return;
    setLoading(true);
    setError(null);
    try {
      await financeApi.resolveUnmatched(txn.id, {
        billId: selectedBillId,
        note: note.trim() || undefined,
      });
      toast.success('Đã đối soát giao dịch vào hóa đơn học phí');
      onResolved?.();
      onOpenChange(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể đối soát giao dịch');
    } finally {
      setLoading(false);
    }
  };

  const unpaidBills = billsQuery.data ?? [];

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-xl">
        <DialogHeader>
          <DialogTitle>Đối soát giao dịch SePay chưa khớp</DialogTitle>
          <DialogDescription>
            Chọn hóa đơn học phí chưa thanh toán để gắn với khoản chuyển khoản này.
          </DialogDescription>
        </DialogHeader>

        {txn && (
          <div className="mt-4 flex min-h-0 flex-1 flex-col">
            <DialogBody className="space-y-4">
            <div className="rounded-md border border-border bg-muted/40 p-3 text-xs space-y-1">
              <div className="flex items-center justify-between">
                <span className="text-muted-foreground">Số tiền ngân hàng nhận:</span>
                <MoneyText amount={txn.amount} className="text-sm font-bold text-foreground" />
              </div>
              <div className="flex items-center justify-between">
                <span className="text-muted-foreground">Mã GD:</span>
                <code className="font-mono">{txn.bankTxnId || '—'}</code>
              </div>
              <div>
                <span className="text-muted-foreground">Nội dung CK: </span>
                <span className="font-medium text-foreground">{txn.content || '—'}</span>
              </div>
            </div>

            {error && (
              <div
                role="alert"
                className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                <span>{error}</span>
              </div>
            )}

            <div className="space-y-2">
              <Label>Tìm hóa đơn chưa đóng</Label>
              <div className="relative">
                <Search
                  className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground"
                  aria-hidden="true"
                />
                <Input
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  placeholder="Tìm theo tên học viên, email, mã CK..."
                  className="pl-9"
                />
              </div>

              <div className="max-h-52 overflow-y-auto divide-y divide-border rounded-md border border-border">
                {billsQuery.isLoading ? (
                  <div className="py-6 text-center text-xs text-muted-foreground">
                    Đang tải hóa đơn...
                  </div>
                ) : unpaidBills.length === 0 ? (
                  <div className="py-6 text-center text-xs text-muted-foreground">
                    Không tìm thấy hóa đơn chưa đóng phù hợp.
                  </div>
                ) : (
                  unpaidBills.map((b) => {
                    const selected = selectedBillId === b.id;
                    return (
                      <button
                        key={b.id}
                        type="button"
                        onClick={() => setSelectedBillId(b.id)}
                        className={cn(
                          'flex w-full items-center justify-between gap-3 px-3 py-2.5 text-left text-xs transition-colors hover:bg-muted/50 cursor-pointer',
                          selected && 'bg-accent'
                        )}
                      >
                        <div className="min-w-0 flex-1">
                          <div className="font-semibold text-foreground truncate">
                            {b.studentName} · {b.courseName}
                          </div>
                          <div className="text-muted-foreground truncate">
                            {b.title} · <code className="font-mono">{b.transferContent}</code>
                          </div>
                        </div>
                        <div className="flex items-center gap-2 shrink-0">
                          <StatusBadge status={b.status} />
                          <MoneyText amount={b.amount - b.paid} className="font-bold" />
                          {selected && <Check className="h-4 w-4 text-primary" aria-hidden="true" />}
                        </div>
                      </button>
                    );
                  })
                )}
              </div>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="resolve-note">Ghi chú đối soát</Label>
              <Textarea
                id="resolve-note"
                rows={2}
                value={note}
                onChange={(e) => setNote(e.target.value)}
                placeholder="Ví dụ: Học viên ghi sai cú pháp chuyển khoản"
              />
            </div>
            </DialogBody>

            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                Hủy
              </Button>
              <Button
                type="button"
                disabled={loading || !selectedBillId}
                onClick={() => void handleResolve()}
              >
                {loading && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                Xác nhận gắn hóa đơn
              </Button>
            </DialogFooter>
          </div>
        )}
      </DialogContent>
    </Dialog>
  );
}
