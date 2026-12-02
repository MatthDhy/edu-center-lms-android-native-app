import { cn } from '@/lib/cn';
import { fmtMoney } from '@/lib/format';

export function MoneyText({
  amount,
  className,
}: {
  amount?: number | null;
  className?: string;
}) {
  return <span className={cn('tabular-nums whitespace-nowrap', className)}>{fmtMoney(amount)}</span>;
}
