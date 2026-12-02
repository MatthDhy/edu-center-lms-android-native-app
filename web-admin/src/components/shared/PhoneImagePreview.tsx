import * as React from 'react';
import { ImageIcon, Smartphone } from 'lucide-react';
import { cn } from '@/lib/cn';

interface PhoneImagePreviewProps {
  src?: string | null;
  file?: File | null;
  alt?: string;
  title?: string;
  subtitle?: string;
  width?: number | null;
  height?: number | null;
  emptyText?: string;
  className?: string;
}

export function PhoneImagePreview({
  src,
  file,
  alt = 'Xem trước ảnh trên điện thoại',
  title,
  subtitle,
  width,
  height,
  emptyText = 'Chưa có ảnh xem trước',
  className,
}: PhoneImagePreviewProps) {
  const [objectUrl, setObjectUrl] = React.useState<string | null>(null);

  React.useEffect(() => {
    if (!file) {
      setObjectUrl(null);
      return;
    }
    const url = URL.createObjectURL(file);
    setObjectUrl(url);
    return () => {
      URL.revokeObjectURL(url);
    };
  }, [file]);

  const resolvedSrc = objectUrl || src || null;

  return (
    <div
      className={cn(
        'mx-auto w-full max-w-[360px] rounded-[24px] border-4 border-foreground/80 bg-card shadow-sm overflow-hidden',
        className
      )}
    >
      {/* Thanh trạng thái mô phỏng Android */}
      <div className="flex items-center justify-between border-b border-border bg-muted px-4 py-2 text-[11px] font-medium text-muted-foreground">
        <span className="inline-flex items-center gap-1.5">
          <Smartphone className="h-3.5 w-3.5" aria-hidden="true" />
          Xem trước Android · 360px
        </span>
        {width && height ? (
          <span className="tabular-nums">
            {width}×{height}px
          </span>
        ) : (
          <span>fitCenter</span>
        )}
      </div>

      <div className="p-4 space-y-3 bg-background/40">
        {(title || subtitle) && (
          <div className="space-y-1">
            {title && (
              <div className="font-heading text-sm font-semibold text-foreground break-words">
                {title}
              </div>
            )}
            {subtitle && (
              <p className="text-xs text-muted-foreground whitespace-pre-wrap break-words">
                {subtitle}
              </p>
            )}
          </div>
        )}

        <div className="flex min-h-[180px] w-full items-center justify-center rounded-md border border-border bg-card p-2">
          {resolvedSrc ? (
            <img
              src={resolvedSrc}
              alt={alt}
              className="max-h-[380px] w-full object-contain rounded-sm"
            />
          ) : (
            <div className="flex flex-col items-center gap-2 py-8 text-center text-muted-foreground">
              <ImageIcon className="h-7 w-7 opacity-60" aria-hidden="true" />
              <span className="text-xs">{emptyText}</span>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
