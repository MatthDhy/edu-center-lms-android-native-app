import { useQuery } from '@tanstack/react-query';
import { ReceiptText } from 'lucide-react';
import { financeApi } from '@/api/endpoints/finance';
import { queryKeys } from '@/api/query-keys';
import { DateText } from '@/components/shared/DateText';
import { ErrorState } from '@/components/shared/ErrorState';
import { MoneyText } from '@/components/shared/MoneyText';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Skeleton } from '@/components/ui/skeleton';

interface ReceiptModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  paymentId: number | null;
}

export function ReceiptModal({ open, onOpenChange, paymentId }: ReceiptModalProps) {
  const query = useQuery({
    queryKey: queryKeys.tuitionReceipt(paymentId ?? 0),
    queryFn: () => financeApi.receipt(paymentId!).then((r) => r.data),
    enabled: open && Boolean(paymentId),
  });

  const receipt = query.data;

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <ReceiptText className="h-4 w-4" aria-hidden="true" />
            Biên lai thu học phí
          </DialogTitle>
          <DialogDescription>
            {receipt ? `Số biên lai: ${receipt.receiptNo}` : 'Chi tiết chứng từ thanh toán'}
          </DialogDescription>
        </DialogHeader>

        {query.isLoading ? (
          <div className="mt-4 space-y-2">
            <Skeleton className="h-28 w-full" />
          </div>
        ) : query.isError ? (
          <ErrorState message={query.error.message} onRetry={() => void query.refetch()} />
        ) : receipt ? (
          <div className="mt-4 space-y-3 rounded-md border border-border bg-muted/30 p-4 text-sm">
            <div className="flex justify-between">
              <span className="text-muted-foreground">Số biên lai</span>
              <span className="font-mono font-bold">{receipt.receiptNo}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-muted-foreground">Học viên</span>
              <span className="font-semibold">{receipt.studentName}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-muted-foreground">Lớp học</span>
              <span className="font-medium">{receipt.courseName}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-muted-foreground">Khoản thu</span>
              <span>{receipt.title}</span>
            </div>
            <div className="flex justify-between items-center">
              <span className="text-muted-foreground">Phương thức</span>
              <StatusBadge status={receipt.method} />
            </div>
            <div className="flex justify-between">
              <span className="text-muted-foreground">Thời gian</span>
              <DateText value={receipt.paidAt} mode="datetime" />
            </div>
            {receipt.transferContent && (
              <div className="flex justify-between">
                <span className="text-muted-foreground">Nội dung CK</span>
                <code className="font-mono text-xs">{receipt.transferContent}</code>
              </div>
            )}
            <div className="border-t border-border pt-2 flex justify-between items-baseline">
              <span className="font-semibold">Số tiền đã thu</span>
              <MoneyText amount={receipt.amount} className="text-lg font-bold" />
            </div>
          </div>
        ) : null}

        <DialogFooter>
          <Button type="button" onClick={() => onOpenChange(false)}>
            Đóng
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
