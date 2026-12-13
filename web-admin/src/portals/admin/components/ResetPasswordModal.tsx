import * as React from 'react';
import { AlertCircle, Check, Copy, KeyRound, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { usersApi } from '@/api/endpoints/users';
import type { UserDto } from '@/api/types';
import { copyToClipboard } from '@/lib/clipboard';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';

interface ResetPasswordModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  user: UserDto | null;
  onSuccess?: () => void;
}

export function ResetPasswordModal({
  open,
  onOpenChange,
  user,
  onSuccess,
}: ResetPasswordModalProps) {
  const [loading, setLoading] = React.useState(false);
  const [tempPassword, setTempPassword] = React.useState<string | null>(null);
  const [error, setError] = React.useState<string | null>(null);
  const [copied, setCopied] = React.useState(false);

  React.useEffect(() => {
    if (!open) return;
    setTempPassword(null);
    setError(null);
    setCopied(false);
  }, [open, user]);

  const handleConfirm = async () => {
    if (!user) return;
    setLoading(true);
    setError(null);
    try {
      const res = await usersApi.resetPassword(user.id);
      setTempPassword(res.data.tempPassword);
      toast.success('Đã cấp lại mật khẩu tạm mới');
      onSuccess?.();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể cấp lại mật khẩu');
    } finally {
      setLoading(false);
    }
  };

  const handleCopy = async () => {
    if (!tempPassword) return;
    const ok = await copyToClipboard(tempPassword);
    if (ok) {
      setCopied(true);
      toast.success('Đã sao chép mật khẩu tạm');
      setTimeout(() => setCopied(false), 2000);
    } else {
      toast.error('Không thể tự động sao chép, vui lòng chọn và sao chép thủ công');
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <KeyRound className="h-4 w-4" aria-hidden="true" />
            Cấp lại mật khẩu tạm
          </DialogTitle>
          <DialogDescription>
            {user
              ? `Tài khoản: ${user.fullName} (${user.email})`
              : 'Đặt lại mật khẩu mới cho tài khoản'}
          </DialogDescription>
        </DialogHeader>

        {tempPassword ? (
          <div className="mt-4 space-y-4">
            <div className="rounded-md border border-[#ABEFC6] bg-[#ECFDF3] p-3 text-sm text-[#067647]">
              Mật khẩu tạm mới đã được tạo. Người dùng sẽ phải đổi mật khẩu ngay ở lần đăng nhập kế tiếp.
            </div>
            <div className="flex items-center justify-between gap-2 rounded-md border border-border bg-muted/40 px-3 py-2.5">
              <code className="font-mono text-base font-bold tracking-wider">{tempPassword}</code>
              <Button type="button" size="sm" variant="outline" onClick={() => void handleCopy()}>
                {copied ? (
                  <>
                    <Check className="h-3.5 w-3.5" aria-hidden="true" />
                    Đã chép
                  </>
                ) : (
                  <>
                    <Copy className="h-3.5 w-3.5" aria-hidden="true" />
                    Sao chép mật khẩu
                  </>
                )}
              </Button>
            </div>
            <DialogFooter>
              <Button type="button" className="w-full" onClick={() => onOpenChange(false)}>
                Đóng
              </Button>
            </DialogFooter>
          </div>
        ) : (
          <div className="mt-4 space-y-4">
            <p className="text-sm text-muted-foreground">
              Mật khẩu cũ của tài khoản sẽ bị vô hiệu hóa ngay lập tức và hệ thống sinh mật khẩu tạm ngẫu nhiên mới.
            </p>
            {error && (
              <div
                role="alert"
                className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                <span>{error}</span>
              </div>
            )}
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                Hủy
              </Button>
              <Button type="button" disabled={loading} onClick={() => void handleConfirm()}>
                {loading && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                Xác nhận cấp lại
              </Button>
            </DialogFooter>
          </div>
        )}
      </DialogContent>
    </Dialog>
  );
}
