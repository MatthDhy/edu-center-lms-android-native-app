import * as React from 'react';
import { createPortal } from 'react-dom';
import { cn } from '@/lib/cn';

interface DropdownContextValue {
  open: boolean;
  setOpen: (open: boolean) => void;
  triggerRef: React.RefObject<HTMLButtonElement>;
  contentRef: React.RefObject<HTMLDivElement>;
}

const DropdownContext = React.createContext<DropdownContextValue | null>(null);

export function DropdownMenu({ children }: { children: React.ReactNode }) {
  const [open, setOpen] = React.useState(false);
  const rootRef = React.useRef<HTMLDivElement>(null);
  const triggerRef = React.useRef<HTMLButtonElement>(null);
  const contentRef = React.useRef<HTMLDivElement>(null);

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
      if (contentRef.current && contentRef.current.contains(e.target as Node)) return;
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
    <DropdownContext.Provider value={{ open, setOpen, triggerRef, contentRef }}>
      <div ref={rootRef} className="relative inline-block text-left">
        {children}
      </div>
    </DropdownContext.Provider>
  );
}

export function DropdownMenuTrigger({
  children,
  className,
  ...props
}: React.ButtonHTMLAttributes<HTMLButtonElement>) {
  const ctx = React.useContext(DropdownContext);
  if (!ctx) throw new Error('DropdownMenuTrigger must be used inside DropdownMenu');
  return (
    <button
      ref={ctx.triggerRef}
      type="button"
      aria-expanded={ctx.open}
      aria-haspopup="menu"
      onClick={() => ctx.setOpen(!ctx.open)}
      className={cn('cursor-pointer', className)}
      {...props}
    >
      {children}
    </button>
  );
}

export function DropdownMenuContent({
  align = 'end',
  className,
  children,
}: {
  align?: 'start' | 'end';
  className?: string;
  children: React.ReactNode;
}) {
  const ctx = React.useContext(DropdownContext);
  const [pos, setPos] = React.useState<{ top?: number; bottom?: number; left: number; maxHeight: number } | null>(null);

  React.useLayoutEffect(() => {
    if (!ctx?.open || !ctx.triggerRef.current) {
      setPos(null);
      return;
    }
    const trig = ctx.triggerRef.current.getBoundingClientRect();
    const menuWidth = ctx.contentRef.current?.offsetWidth || 200;
    const spaceBelow = window.innerHeight - trig.bottom - 8;
    const spaceAbove = trig.top - 8;
    const openUp = spaceBelow < 180 && spaceAbove > spaceBelow;
    const rawLeft = align === 'end' ? trig.right - menuWidth : trig.left;
    const left = Math.max(8, Math.min(rawLeft, window.innerWidth - menuWidth - 8));
    if (openUp) {
      setPos({
        bottom: window.innerHeight - trig.top + 6,
        left,
        maxHeight: Math.max(100, Math.min(320, spaceAbove)),
      });
    } else {
      setPos({
        top: trig.bottom + 6,
        left,
        maxHeight: Math.max(100, Math.min(320, spaceBelow)),
      });
    }
  }, [ctx?.open, ctx?.triggerRef, ctx?.contentRef, align]);

  if (!ctx || !ctx.open) return null;

  return createPortal(
    <div
      ref={ctx.contentRef}
      role="menu"
      style={
        pos
          ? { top: pos.top, bottom: pos.bottom, left: pos.left, maxHeight: pos.maxHeight }
          : { visibility: 'hidden', top: 0, left: 0 }
      }
      className={cn(
        'fixed z-[70] min-w-[190px] overflow-y-auto rounded-md border border-border bg-popover p-1 text-popover-foreground shadow-md',
        className
      )}
    >
      {children}
    </div>,
    document.body
  );
}

export function DropdownMenuItem({
  className,
  onClick,
  children,
  disabled,
  ...props
}: React.ButtonHTMLAttributes<HTMLButtonElement>) {
  const ctx = React.useContext(DropdownContext);
  return (
    <button
      type="button"
      role="menuitem"
      disabled={disabled}
      onClick={(e) => {
        onClick?.(e);
        ctx?.setOpen(false);
      }}
      className={cn(
        'flex w-full items-center gap-2 rounded-sm px-2.5 py-1.5 text-left text-sm transition-colors hover:bg-accent hover:text-accent-foreground focus-visible:outline-none focus-visible:bg-accent disabled:pointer-events-none disabled:opacity-50 cursor-pointer',
        className
      )}
      {...props}
    >
      {children}
    </button>
  );
}

export function DropdownMenuLabel({
  className,
  ...props
}: React.HTMLAttributes<HTMLDivElement>) {
  return (
    <div className={cn('px-2.5 py-1.5 text-xs font-semibold text-muted-foreground', className)} {...props} />
  );
}

export function DropdownMenuSeparator({ className }: { className?: string }) {
  return <div className={cn('my-1 h-px bg-border', className)} />;
}
