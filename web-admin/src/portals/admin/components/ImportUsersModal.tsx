import * as React from 'react';
import { AlertCircle, CheckCircle2, Download, FileSpreadsheet, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { usersApi } from '@/api/endpoints/users';
import type { UserImportResultDto } from '@/api/types';
import { FileDropzone } from '@/components/shared/FileDropzone';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogBody,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { downloadBlob } from '@/lib/month';

interface ImportUsersModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onDone?: () => void;
}

export function ImportUsersModal({ open, onOpenChange, onDone }: ImportUsersModalProps) {
  const [file, setFile] = React.useState<File | null>(null);
  const [loading, setLoading] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);
  const [result, setResult] = React.useState<UserImportResultDto | null>(null);

  React.useEffect(() => {
    if (!open) return;
    setFile(null);
    setError(null);
    setResult(null);
  }, [open]);

  const handleDownloadTemplate = async () => {
    try {
      const blob = await usersApi.importTemplate();
      downloadBlob(blob, 'users_template.xlsx');
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Không tải được file mẫu');
    }
  };

  const handleImport = async () => {
    if (!file) return;
    setLoading(true);
    setError(null);
    try {
      const res = await usersApi.importExcel(file);
      setResult(res.data);
      toast.success(`Đã nhập thành công ${res.data.created} tài khoản`);
      onDone?.();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể nhập file Excel');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>Nhập tài khoản từ Excel</DialogTitle>
          <DialogDescription>
            Hỗ trợ tệp .xlsx với các cột fullName, email, phone (tùy chọn), role (STUDENT hoặc TEACHER). Tối đa 500 dòng.
          </DialogDescription>
        </DialogHeader>

        {result ? (
          <div className="mt-4 flex min-h-0 flex-1 flex-col">
            <DialogBody className="space-y-4">
            <div className="flex items-center gap-2.5 rounded-md border border-[#ABEFC6] bg-[#ECFDF3] p-3.5 text-sm text-[#067647]">
              <CheckCircle2 className="h-5 w-5 shrink-0" aria-hidden="true" />
              <span>
                Đã tạo thành công <strong className="tabular-nums">{result.created}</strong> tài khoản. Mật khẩu tạm đã được gửi qua email.
              </span>
            </div>

            {result.failed.length > 0 && (
              <div className="rounded-md border border-destructive/30 overflow-hidden">
                <div className="bg-destructive/10 px-3 py-2 text-xs font-semibold text-destructive">
                  {result.failed.length} dòng bị lỗi (không tạo)
                </div>
                <ul className="max-h-48 divide-y divide-border overflow-y-auto text-xs">
                  {result.failed.map((f, idx) => (
                    <li key={idx} className="px-3 py-2">
                      <span className="font-semibold">Dòng {f.row}</span>
                      {f.email ? ` · ${f.email}` : ''}
                      <div className="text-destructive mt-0.5">{f.error}</div>
                    </li>
                  ))}
                </ul>
              </div>
            )}
            </DialogBody>

            <DialogFooter>
              <Button type="button" onClick={() => onOpenChange(false)}>
                Đóng
              </Button>
            </DialogFooter>
          </div>
        ) : (
          <div className="mt-4 flex min-h-0 flex-1 flex-col">
            <DialogBody className="space-y-4">
            {error && (
              <div
                role="alert"
                className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                <span>{error}</span>
              </div>
            )}

            <div className="flex items-center justify-between rounded-md border border-border bg-muted/40 px-3 py-2">
              <span className="text-xs text-muted-foreground">Chưa có mẫu chuẩn?</span>
              <Button
                type="button"
                variant="link"
                size="sm"
                className="h-auto p-0"
                onClick={() => void handleDownloadTemplate()}
              >
                <Download className="h-3.5 w-3.5" aria-hidden="true" />
                Tải file mẫu .xlsx
              </Button>
            </div>

            <FileDropzone
              accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
              maxSizeMB={10}
              onFiles={(files) => setFile(files[0] ?? null)}
              title={file ? file.name : 'Chọn hoặc kéo thả file .xlsx'}
              hint={file ? `${Math.round(file.size / 1024)} KB · Bấm để chọn tệp khác` : 'Định dạng .xlsx · Tối đa 10 MB'}
            />

            {file && (
              <div className="flex items-center gap-2 text-xs text-foreground">
                <FileSpreadsheet className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
                <span className="truncate font-medium">{file.name}</span>
              </div>
            )}
            </DialogBody>

            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                Hủy
              </Button>
              <Button type="button" disabled={!file || loading} onClick={() => void handleImport()}>
                {loading && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                Nhập tài khoản
              </Button>
            </DialogFooter>
          </div>
        )}
      </DialogContent>
    </Dialog>
  );
}
