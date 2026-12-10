import * as React from 'react';
import { Skeleton } from '@/components/ui/skeleton';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import { cn } from '@/lib/cn';
import { EmptyState } from './EmptyState';

export interface DataColumn<T> {
  key: string;
  header: React.ReactNode;
  cell: (row: T) => React.ReactNode;
  className?: string;
  headerClassName?: string;
}

interface DataTableProps<T> {
  data: T[];
  columns: DataColumn<T>[];
  rowKey: (row: T, index: number) => string | number;
  loading?: boolean;
  skeletonRows?: number;
  emptyTitle?: string;
  emptyDescription?: string;
  emptyAction?: React.ReactNode;
  stickyFirstCol?: boolean;
  stickyLastCol?: boolean;
  onRowClick?: (row: T) => void;
  className?: string;
}

export function DataTable<T>({
  data,
  columns,
  rowKey,
  loading = false,
  skeletonRows = 5,
  emptyTitle = 'Chưa có dữ liệu',
  emptyDescription,
  emptyAction,
  stickyFirstCol = false,
  stickyLastCol = false,
  onRowClick,
  className,
}: DataTableProps<T>) {
  if (loading) {
    return (
      <div className={cn('rounded-lg border border-border bg-card', className)}>
        <Table>
          <TableHeader>
            <TableRow>
              {columns.map((col) => (
                <TableHead key={col.key} className={col.headerClassName}>
                  {col.header}
                </TableHead>
              ))}
            </TableRow>
          </TableHeader>
          <TableBody>
            {Array.from({ length: skeletonRows }).map((_, rIdx) => (
              <TableRow key={rIdx}>
                {columns.map((col) => (
                  <TableCell key={col.key}>
                    <Skeleton className="h-4 w-full max-w-[160px]" />
                  </TableCell>
                ))}
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </div>
    );
  }

  if (data.length === 0) {
    return (
      <EmptyState
        title={emptyTitle}
        description={emptyDescription}
        action={emptyAction}
        className={className}
      />
    );
  }

  return (
    <div className={cn('rounded-lg border border-border bg-card overflow-hidden', className)}>
      <Table>
        <TableHeader>
          <TableRow>
            {columns.map((col, idx) => (
              <TableHead
                key={col.key}
                className={cn(
                  stickyFirstCol &&
                    idx === 0 &&
                    'sticky left-0 z-10 bg-card shadow-[1px_0_0_0_var(--border)]',
                  stickyLastCol &&
                    idx === columns.length - 1 &&
                    'sticky right-0 z-10 bg-card shadow-[-1px_0_0_0_var(--border)]',
                  col.headerClassName
                )}
              >
                {col.header}
              </TableHead>
            ))}
          </TableRow>
        </TableHeader>
        <TableBody>
          {data.map((row, rIdx) => (
            <TableRow
              key={rowKey(row, rIdx)}
              onClick={onRowClick ? () => onRowClick(row) : undefined}
              className={cn(onRowClick && 'cursor-pointer')}
            >
              {columns.map((col, cIdx) => (
                <TableCell
                  key={col.key}
                  className={cn(
                    stickyFirstCol &&
                      cIdx === 0 &&
                      'sticky left-0 z-10 bg-card shadow-[1px_0_0_0_var(--border)]',
                    stickyLastCol &&
                      cIdx === columns.length - 1 &&
                      'sticky right-0 z-10 bg-card shadow-[-1px_0_0_0_var(--border)]',
                    col.className
                  )}
                >
                  {col.cell(row)}
                </TableCell>
              ))}
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </div>
  );
}
