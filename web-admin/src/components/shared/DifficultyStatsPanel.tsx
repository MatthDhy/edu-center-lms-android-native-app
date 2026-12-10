import type { DifficultyStatDto } from '@/api/types';
import { StatusBadge } from '@/components/shared/StatusBadge';
import { cn } from '@/lib/cn';

interface DifficultyStatsPanelProps {
  stats?: DifficultyStatDto[];
  title?: string;
  compact?: boolean;
  className?: string;
}

export function DifficultyStatsPanel({
  stats,
  title = 'Thống kê theo mức độ khó',
  compact = false,
  className,
}: DifficultyStatsPanelProps) {
  if (!stats || stats.length === 0) return null;

  return (
    <div className={cn('rounded-lg border border-border bg-card p-4 space-y-3', className)}>
      <div className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
        {title}
      </div>
      <div className={cn('grid gap-2.5', compact ? 'grid-cols-2 sm:grid-cols-4' : 'grid-cols-1 sm:grid-cols-2 lg:grid-cols-4')}>
        {stats.map((item, idx) => {
          const rate = item.avgCorrectRate;
          return (
            <div
              key={item.difficulty ?? `unassigned-${idx}`}
              className="rounded-md border border-border bg-muted/30 p-3 space-y-2"
            >
              <div className="flex items-center justify-between gap-2">
                {item.difficulty ? (
                  <StatusBadge status={item.difficulty} />
                ) : (
                  <StatusBadge status="NEUTRAL" label="Chưa gán độ khó" />
                )}
                <span className="text-xs text-muted-foreground tabular-nums">
                  {item.questionCount} câu
                </span>
              </div>

              <div className="flex items-baseline justify-between gap-2">
                <span className="font-heading text-lg font-bold tabular-nums text-foreground">
                  {rate != null ? `${rate}%` : '—'}
                </span>
                <span className="text-[11px] text-muted-foreground tabular-nums">
                  {item.correctCount}/{item.totalCount} lượt đúng
                </span>
              </div>

              <div className="h-1.5 w-full overflow-hidden rounded-full bg-muted">
                <div
                  className={cn(
                    'h-full transition-all',
                    rate != null && rate < 50 ? 'bg-destructive' : 'bg-primary'
                  )}
                  style={{ width: `${Math.min(100, Math.max(0, rate ?? 0))}%` }}
                />
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
