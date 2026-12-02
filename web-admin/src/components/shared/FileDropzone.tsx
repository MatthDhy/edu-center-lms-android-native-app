import * as React from 'react';
import { UploadCloud } from 'lucide-react';
import { toast } from 'sonner';
import { cn } from '@/lib/cn';

interface FileDropzoneProps {
  accept?: string;
  maxSizeMB?: number;
  multiple?: boolean;
  onFiles: (files: File[]) => void;
  title?: string;
  hint?: string;
  disabled?: boolean;
  className?: string;
}

export function FileDropzone({
  accept,
  maxSizeMB = 5,
  multiple = false,
  onFiles,
  title = 'Kéo thả tệp vào đây hoặc bấm để chọn',
  hint,
  disabled = false,
  className,
}: FileDropzoneProps) {
  const inputRef = React.useRef<HTMLInputElement>(null);
  const [dragging, setDragging] = React.useState(false);

  const handleSelected = (list: FileList | null) => {
    if (!list || list.length === 0) return;
    const files = Array.from(list);
    const maxBytes = maxSizeMB * 1024 * 1024;
    const valid: File[] = [];

    for (const f of files) {
      if (f.size > maxBytes) {
        toast.error(`Tệp "${f.name}" vượt quá giới hạn ${maxSizeMB} MB`);
        continue;
      }
      valid.push(f);
    }

    if (valid.length > 0) {
      onFiles(multiple ? valid : [valid[0]]);
    }
    if (inputRef.current) {
      inputRef.current.value = '';
    }
  };

  return (
    <div
      role="button"
      tabIndex={disabled ? -1 : 0}
      aria-disabled={disabled}
      onClick={() => !disabled && inputRef.current?.click()}
      onKeyDown={(e) => {
        if (!disabled && (e.key === 'Enter' || e.key === ' ')) {
          e.preventDefault();
          inputRef.current?.click();
        }
      }}
      onDragOver={(e) => {
        e.preventDefault();
        if (!disabled) setDragging(true);
      }}
      onDragLeave={() => setDragging(false)}
      onDrop={(e) => {
        e.preventDefault();
        setDragging(false);
        if (!disabled) handleSelected(e.dataTransfer.files);
      }}
      className={cn(
        'flex flex-col items-center justify-center rounded-lg border-2 border-dashed border-border bg-muted/30 px-5 py-7 text-center transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring',
        dragging && 'border-primary bg-accent/60',
        disabled ? 'cursor-not-allowed opacity-50' : 'cursor-pointer hover:border-primary/60',
        className
      )}
    >
      <input
        ref={inputRef}
        type="file"
        accept={accept}
        multiple={multiple}
        disabled={disabled}
        className="hidden"
        onChange={(e) => handleSelected(e.target.files)}
      />
      <div className="mb-2 flex h-10 w-10 items-center justify-center rounded-full bg-card border border-border text-muted-foreground">
        <UploadCloud className="h-5 w-5" aria-hidden="true" />
      </div>
      <p className="text-sm font-medium text-foreground">{title}</p>
      <p className="mt-1 text-xs text-muted-foreground">
        {hint ?? `Dung lượng tối đa ${maxSizeMB} MB`}
      </p>
    </div>
  );
}
