import * as React from 'react';
import { createPortal } from 'react-dom';
import { cn } from '@/lib/cn';

interface PopoverContextValue {
  open: boolean;
  setOpen: (open: boolean) => void;
  triggerRef: React.RefObject<HTMLButtonElement>;
  contentRef: React.RefObject<HTMLDivElement>;
}

const PopoverContext = React.createContext<PopoverContextValue | null>(null);

export function Popover({
  open: controlledOpen,
  onOpenChange,
  className,
  children,
}: {
  open?: boolean;
  onOpenChange?: (open: boolean) => void;
  className?: string;
  children: React.ReactNode;
}) {
  const [uncontrolledOpen, setUncontrolledOpen] = React.useState(false);
  const isControlled = controlledOpen !== undefined;
  const open = isControlled ? controlledOpen : uncontrolledOpen;
  const rootRef = React.useRef<HTMLDivElement>(null);
  const triggerRef = React.useRef<HTMLButtonElement>(null);
  const contentRef = React.useRef<HTMLDivElement>(null);

  const setOpen = React.useCallback(
    (next: boolean) => {
      if (!isControlled) setUncontrolledOpen(next);
      onOpenChange?.(next);
    },
    [isControlled, onOpenChange]
  );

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
  }, [open, setOpen]);

  return (
    <PopoverContext.Provider value={{ open, setOpen, triggerRef, contentRef }}>
      <div ref={rootRef} className={cn('relative inline-block', className)}>
        {children}
      </div>
    </PopoverContext.Provider>
  );
}

export function PopoverTrigger({
  children,
  className,
  ...props
}: React.ButtonHTMLAttributes<HTMLButtonElement>) {
  const ctx = React.useContext(PopoverContext);
  if (!ctx) throw new Error('PopoverTrigger must be used inside Popover');
  return (
    <button
      ref={ctx.triggerRef}
      type="button"
      aria-expanded={ctx.open}
      onClick={() => ctx.setOpen(!ctx.open)}
      className={cn('cursor-pointer', className)}
      {...props}
    >
      {children}
    </button>
  );
}

export function PopoverContent({
  align = 'end',
  className,
  children,
}: {
  align?: 'start' | 'end';
  className?: string;
  children: React.ReactNode;
}) {
  const ctx = React.useContext(PopoverContext);
  const [pos, setPos] = React.useState<{ top?: number; bottom?: number; left: number; maxHeight: number } | null>(null);

  React.useLayoutEffect(() => {
    if (!ctx?.open || !ctx.triggerRef.current) {
      setPos(null);
      return;
    }
    const trig = ctx.triggerRef.current.getBoundingClientRect();
    const contentWidth = ctx.contentRef.current?.offsetWidth || 320;
    const spaceBelow = window.innerHeight - trig.bottom - 8;
    const spaceAbove = trig.top - 8;
    const openUp = spaceBelow < 220 && spaceAbove > spaceBelow;
    const rawLeft = align === 'end' ? trig.right - contentWidth : trig.left;
    const left = Math.max(8, Math.min(rawLeft, window.innerWidth - contentWidth - 8));
    if (openUp) {
      setPos({
        bottom: window.innerHeight - trig.top + 8,
        left,
        maxHeight: Math.max(120, Math.min(480, spaceAbove)),
      });
    } else {
      setPos({
        top: trig.bottom + 8,
        left,
        maxHeight: Math.max(120, Math.min(480, spaceBelow)),
      });
    }
  }, [ctx?.open, ctx?.triggerRef, ctx?.contentRef, align]);

  if (!ctx || !ctx.open) return null;

  return createPortal(
    <div
      ref={ctx.contentRef}
      style={
        pos
          ? { top: pos.top, bottom: pos.bottom, left: pos.left, maxHeight: pos.maxHeight }
          : { visibility: 'hidden', top: 0, left: 0 }
      }
      className={cn(
        'fixed z-[70] w-80 overflow-y-auto rounded-md border border-border bg-popover p-4 text-popover-foreground shadow-md',
        className
      )}
    >
      {children}
    </div>,
    document.body
  );
}
