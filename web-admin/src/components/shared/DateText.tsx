import { cn } from '@/lib/cn';
import { fmtDate, fmtDateTime, fmtTime } from '@/lib/format';

export function DateText({
  value,
  mode = 'date',
  className,
}: {
  value?: string | Date | null;
  mode?: 'date' | 'datetime' | 'time';
  className?: string;
}) {
  const formatted =
    mode === 'datetime' ? fmtDateTime(value) : mode === 'time' ? fmtTime(value) : fmtDate(value);

  return <span className={cn('tabular-nums whitespace-nowrap', className)}>{formatted}</span>;
}
