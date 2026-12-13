import * as React from 'react';
import { createPortal } from 'react-dom';
import { Check, ChevronDown } from 'lucide-react';
import { cn } from '@/lib/cn';

interface SelectContextValue {
  value: string;
  onValueChange: (value: string) => void;
  open: boolean;
  setOpen: (open: boolean) => void;
  labels: Record<string, string>;
  registerLabel: (val: string, label: string) => void;
  unregisterLabel: (val: string, label: string) => void;
  triggerRef: React.MutableRefObject<HTMLButtonElement | null>;
  contentRef: React.RefObject<HTMLDivElement>;
  disabled?: boolean;
}

function extractTextLabel(node: React.ReactNode): string {
  if (node === null || node === undefined || typeof node === 'boolean') return '';
  if (typeof node === 'string' || typeof node === 'number') return String(node);
  if (Array.isArray(node)) {
    return node.map(extractTextLabel).join('').replace(/\s+/g, ' ').trim();
  }
  if (React.isValidElement<{ children?: React.ReactNode }>(node)) {
    return extractTextLabel(node.props.children);
  }
  return '';
}

const SelectContext = React.createContext<SelectContextValue | null>(null);

export interface SelectProps {
  value?: string;
  defaultValue?: string;
  onValueChange?: (value: string) => void;
  disabled?: boolean;
  children: React.ReactNode;
}

export function Select({
  value: controlledValue,
  defaultValue = '',
  onValueChange,
  disabled,
  children,
}: SelectProps) {
  const [uncontrolled, setUncontrolled] = React.useState(defaultValue);
  const [open, setOpen] = React.useState(false);
  const [labels, setLabels] = React.useState<Record<string, string>>({});
  const rootRef = React.useRef<HTMLDivElement>(null);
  const triggerRef = React.useRef<HTMLButtonElement | null>(null);
  const contentRef = React.useRef<HTMLDivElement>(null);

  const isControlled = controlledValue !== undefined;
  const value = isControlled ? controlledValue : uncontrolled;

  const handleValueChange = React.useCallback(
    (next: string) => {
      if (!isControlled) setUncontrolled(next);
      onValueChange?.(next);
      setOpen(false);
    },
    [isControlled, onValueChange]
  );

  const registerLabel = React.useCallback((val: string, label: string) => {
    setLabels((prev) => (prev[val] === label ? prev : { ...prev, [val]: label }));
  }, []);

  const unregisterLabel = React.useCallback((val: string, label: string) => {
    setLabels((prev) => {
      if (prev[val] !== label) return prev;
      const next = { ...prev };
      delete next[val];
      return next;
    });
  }, []);

  React.useEffect(() => {
    if (!open) return;
    const onPointerDown = (e: MouseEvent) => {
      const target = e.target as Node;
      if (
        !rootRef.current?.contains(target) &&
        !contentRef.current?.contains(target)
      ) {
        setOpen(false);
      }
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.stopPropagation();
        setOpen(false);
      }
    };
    const onScroll = (e: Event) => {
      if (contentRef.current && contentRef.current.contains(e.target as Node)) {
        return;
      }
      setOpen(false);
    };
    const onResize = () => setOpen(false);
    document.addEventListener('mousedown', onPointerDown, true);
    document.addEventListener('keydown', onKeyDown, true);
    window.addEventListener('scroll', onScroll, true);
    window.addEventListener('resize', onResize);
    return () => {
      document.removeEventListener('mousedown', onPointerDown, true);
      document.removeEventListener('keydown', onKeyDown, true);
      window.removeEventListener('scroll', onScroll, true);
      window.removeEventListener('resize', onResize);
    };
  }, [open]);

  return (
    <SelectContext.Provider
      value={{
        value,
        onValueChange: handleValueChange,
        open,
        setOpen,
        labels,
        registerLabel,
        unregisterLabel,
        triggerRef,
        contentRef,
        disabled,
      }}
    >
      <div ref={rootRef} data-slot="select" className="relative w-full">
        {children}
      </div>
    </SelectContext.Provider>
  );
}

export const SelectTrigger = React.forwardRef<
  HTMLButtonElement,
  React.ButtonHTMLAttributes<HTMLButtonElement>
>(({ className, children, ...props }, ref) => {
  const ctx = React.useContext(SelectContext);
  if (!ctx) throw new Error('SelectTrigger must be used inside Select');

  const setRefs = React.useCallback(
    (node: HTMLButtonElement | null) => {
      ctx.triggerRef.current = node;
      if (typeof ref === 'function') ref(node);
      else if (ref) ref.current = node;
    },
    [ctx, ref]
  );

  return (
    <button
      ref={setRefs}
      type="button"
      role="combobox"
      aria-expanded={ctx.open}
      disabled={ctx.disabled || props.disabled}
      onClick={() => ctx.setOpen(!ctx.open)}
      className={cn(
        'flex h-9 w-full items-center justify-between gap-2 rounded-md border border-input bg-card px-3 py-2 text-sm text-foreground transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-50 cursor-pointer',
        className
      )}
      {...props}
    >
      <span className="truncate text-left">{children}</span>
      <ChevronDown className="h-4 w-4 shrink-0 text-muted-foreground" aria-hidden="true" />
    </button>
  );
});
SelectTrigger.displayName = 'SelectTrigger';

export function SelectValue({ placeholder }: { placeholder?: string }) {
  const ctx = React.useContext(SelectContext);
  if (!ctx) throw new Error('SelectValue must be used inside Select');
  const label = ctx.value ? ctx.labels[ctx.value] : undefined;
  return (
    <span className={cn(!label && 'text-muted-foreground')}>
      {label || placeholder || 'Chọn...'}
    </span>
  );
}

export function SelectContent({
  className,
  children,
}: {
  className?: string;
  children: React.ReactNode;
}) {
  const ctx = React.useContext(SelectContext);
  const [pos, setPos] = React.useState<{
    top?: number;
    bottom?: number;
    left: number;
    width: number;
    maxHeight: number;
  } | null>(null);

  React.useLayoutEffect(() => {
    if (!ctx?.open || !ctx.triggerRef.current) {
      setPos(null);
      return;
    }
    const rect = ctx.triggerRef.current.getBoundingClientRect();
    const spaceBelow = window.innerHeight - rect.bottom - 8;
    const spaceAbove = rect.top - 8;
    const openUp = spaceBelow < 220 && spaceAbove > spaceBelow;
    const width = Math.max(rect.width, 140);
    const left = Math.max(8, Math.min(rect.left, window.innerWidth - width - 8));
    if (openUp) {
      setPos({
        bottom: window.innerHeight - rect.top + 4,
        left,
        width,
        maxHeight: Math.max(100, Math.min(240, spaceAbove)),
      });
    } else {
      setPos({
        top: rect.bottom + 4,
        left,
        width,
        maxHeight: Math.max(100, Math.min(240, spaceBelow)),
      });
    }
  }, [ctx?.open, ctx?.triggerRef]);

  if (!ctx || !ctx.open) return <div className="hidden">{children}</div>;

  return createPortal(
    <div
      ref={ctx.contentRef}
      role="listbox"
      style={
        pos
          ? {
              top: pos.top,
              bottom: pos.bottom,
              left: pos.left,
              width: pos.width,
              maxHeight: pos.maxHeight,
            }
          : { visibility: 'hidden', top: 0, left: 0 }
      }
      className={cn(
        'fixed z-[70] overflow-y-auto rounded-md border border-border bg-popover p-1 text-popover-foreground shadow-md',
        className
      )}
    >
      {children}
    </div>,
    document.body
  );
}

export function SelectItem({
  value,
  textValue,
  title,
  children,
  className,
  disabled,
}: {
  value: string;
  textValue?: string;
  title?: string;
  children: React.ReactNode;
  className?: string;
  disabled?: boolean;
}) {
  const ctx = React.useContext(SelectContext);
  if (!ctx) throw new Error('SelectItem must be used inside Select');

  const { registerLabel, unregisterLabel } = ctx;
  const textLabel = (textValue ?? extractTextLabel(children)) || String(value);
  React.useLayoutEffect(() => {
    registerLabel(value, textLabel);
    return () => unregisterLabel(value, textLabel);
  }, [registerLabel, unregisterLabel, value, textLabel]);

  const selected = ctx.value === value;
  return (
    <button
      type="button"
      role="option"
      aria-selected={selected}
      disabled={disabled}
      title={title ?? textLabel}
      onClick={() => ctx.onValueChange(value)}
      className={cn(
        'flex w-full items-center justify-between gap-2 rounded-sm px-2.5 py-1.5 text-left text-sm transition-colors hover:bg-accent hover:text-accent-foreground focus-visible:outline-none focus-visible:bg-accent disabled:pointer-events-none disabled:opacity-50 cursor-pointer',
        selected && 'bg-accent font-medium text-accent-foreground',
        className
      )}
    >
      <span className="truncate">{children}</span>
      {selected && <Check className="h-4 w-4 shrink-0 text-primary" aria-hidden="true" />}
    </button>
  );
}
