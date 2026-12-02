import * as React from 'react';
import { Search } from 'lucide-react';
import { cn } from '@/lib/cn';

interface CommandContextValue {
  query: string;
  setQuery: (q: string) => void;
}

const CommandContext = React.createContext<CommandContextValue>({
  query: '',
  setQuery: () => {},
});

export function Command({
  className,
  children,
}: {
  className?: string;
  children: React.ReactNode;
}) {
  const [query, setQuery] = React.useState('');
  return (
    <CommandContext.Provider value={{ query, setQuery }}>
      <div
        className={cn(
          'flex h-full w-full flex-col overflow-hidden rounded-md border border-border bg-popover text-popover-foreground',
          className
        )}
      >
        {children}
      </div>
    </CommandContext.Provider>
  );
}

export function CommandInput({
  className,
  placeholder = 'Tìm kiếm...',
  ...props
}: React.InputHTMLAttributes<HTMLInputElement>) {
  const { query, setQuery } = React.useContext(CommandContext);
  return (
    <div className="flex items-center border-b border-border px-3">
      <Search className="mr-2 h-4 w-4 shrink-0 text-muted-foreground" aria-hidden="true" />
      <input
        type="text"
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        placeholder={placeholder}
        className={cn(
          'flex h-10 w-full bg-transparent py-2 text-sm outline-none placeholder:text-muted-foreground disabled:cursor-not-allowed disabled:opacity-50',
          className
        )}
        {...props}
      />
    </div>
  );
}

export function CommandList({
  className,
  ...props
}: React.HTMLAttributes<HTMLDivElement>) {
  return (
    <div className={cn('max-h-[300px] overflow-y-auto overflow-x-hidden p-1', className)} {...props} />
  );
}

export function CommandEmpty({
  className,
  children = 'Không tìm thấy kết quả phù hợp.',
}: React.HTMLAttributes<HTMLDivElement>) {
  return <div className={cn('py-6 text-center text-sm text-muted-foreground', className)}>{children}</div>;
}

export function CommandGroup({
  heading,
  className,
  children,
}: {
  heading?: string;
  className?: string;
  children: React.ReactNode;
}) {
  return (
    <div className={cn('overflow-hidden p-1 text-foreground', className)}>
      {heading && (
        <div className="px-2 py-1.5 text-xs font-semibold text-muted-foreground">{heading}</div>
      )}
      {children}
    </div>
  );
}

export function CommandItem({
  value,
  onSelect,
  className,
  children,
  disabled,
}: {
  value?: string;
  onSelect?: (value: string) => void;
  className?: string;
  children: React.ReactNode;
  disabled?: boolean;
}) {
  const { query } = React.useContext(CommandContext);
  const textValue = value ?? (typeof children === 'string' ? children : '');
  if (query && textValue && !textValue.toLowerCase().includes(query.toLowerCase())) {
    return null;
  }
  return (
    <button
      type="button"
      disabled={disabled}
      onClick={() => onSelect?.(textValue)}
      className={cn(
        'flex w-full items-center gap-2 rounded-sm px-2 py-1.5 text-left text-sm transition-colors hover:bg-accent hover:text-accent-foreground focus-visible:outline-none focus-visible:bg-accent disabled:pointer-events-none disabled:opacity-50 cursor-pointer',
        className
      )}
    >
      {children}
    </button>
  );
}
