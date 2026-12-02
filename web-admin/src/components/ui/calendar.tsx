import * as React from 'react';
import {
  addMonths,
  eachDayOfInterval,
  endOfMonth,
  endOfWeek,
  format,
  isSameDay,
  isSameMonth,
  startOfMonth,
  startOfWeek,
  subMonths,
} from 'date-fns';
import { vi } from 'date-fns/locale';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { cn } from '@/lib/cn';

const DAY_HEADERS = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN'];

export interface CalendarProps {
  selected?: Date;
  onSelect?: (date: Date) => void;
  month?: Date;
  onMonthChange?: (date: Date) => void;
  className?: string;
}

export function Calendar({
  selected,
  onSelect,
  month: controlledMonth,
  onMonthChange,
  className,
}: CalendarProps) {
  const [internalMonth, setInternalMonth] = React.useState<Date>(
    () => controlledMonth ?? selected ?? new Date()
  );
  const currentMonth = controlledMonth ?? internalMonth;

  const setMonth = (next: Date) => {
    if (!controlledMonth) setInternalMonth(next);
    onMonthChange?.(next);
  };

  const monthStart = startOfMonth(currentMonth);
  const monthEnd = endOfMonth(currentMonth);
  const gridStart = startOfWeek(monthStart, { weekStartsOn: 1 });
  const gridEnd = endOfWeek(monthEnd, { weekStartsOn: 1 });
  const days = eachDayOfInterval({ start: gridStart, end: gridEnd });

  return (
    <div className={cn('w-[280px] rounded-md border border-border bg-card p-3', className)}>
      <div className="mb-3 flex items-center justify-between">
        <button
          type="button"
          aria-label="Tháng trước"
          onClick={() => setMonth(subMonths(currentMonth, 1))}
          className="inline-flex h-7 w-7 items-center justify-center rounded-md border border-border hover:bg-accent focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring cursor-pointer"
        >
          <ChevronLeft className="h-4 w-4" aria-hidden="true" />
        </button>
        <div className="text-sm font-semibold capitalize">
          {format(currentMonth, 'MMMM yyyy', { locale: vi })}
        </div>
        <button
          type="button"
          aria-label="Tháng sau"
          onClick={() => setMonth(addMonths(currentMonth, 1))}
          className="inline-flex h-7 w-7 items-center justify-center rounded-md border border-border hover:bg-accent focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring cursor-pointer"
        >
          <ChevronRight className="h-4 w-4" aria-hidden="true" />
        </button>
      </div>

      <div className="grid grid-cols-7 gap-1 text-center">
        {DAY_HEADERS.map((d) => (
          <div key={d} className="py-1 text-xs font-medium text-muted-foreground">
            {d}
          </div>
        ))}
        {days.map((day) => {
          const outside = !isSameMonth(day, currentMonth);
          const isSelected = selected ? isSameDay(day, selected) : false;
          const isToday = isSameDay(day, new Date());
          return (
            <button
              key={day.toISOString()}
              type="button"
              onClick={() => onSelect?.(day)}
              className={cn(
                'inline-flex h-8 w-8 items-center justify-center rounded-md text-xs tabular-nums transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring cursor-pointer',
                outside && 'text-muted-foreground/50',
                !isSelected && 'hover:bg-accent hover:text-accent-foreground',
                isToday && !isSelected && 'border border-primary/40 font-semibold',
                isSelected && 'bg-primary text-primary-foreground font-semibold'
              )}
            >
              {day.getDate()}
            </button>
          );
        })}
      </div>
    </div>
  );
}
