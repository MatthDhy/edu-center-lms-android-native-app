import * as React from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { AlertCircle, Check, CheckCircle2, Copy, KeyRound, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { z } from 'zod';
import { usersApi } from '@/api/endpoints/users';
import type { Role, UserDto } from '@/api/types';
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
import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from '@/components/ui/form';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { cn } from '@/lib/cn';
import { copyToClipboard } from '@/lib/clipboard';

const userSchema = z.object({
  fullName: z.string().trim().min(1, 'Họ tên không được để trống'),
  email: z.string().trim().min(1, 'Email không được để trống').email('Email không hợp lệ'),
  phone: z.string().trim().optional(),
  role: z.enum(['STUDENT', 'TEACHER']),
});

type UserFormValues = z.infer<typeof userSchema>;

interface UserFormModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  user?: UserDto | null;
  defaultRole?: 'STUDENT' | 'TEACHER';
  onSaved?: () => void;
}

export function UserFormModal({
  open,
  onOpenChange,
  user,
  defaultRole = 'STUDENT',
  onSaved,
}: UserFormModalProps) {
  const editing = Boolean(user);
  const [serverError, setServerError] = React.useState<string | null>(null);
  const [createdUser, setCreatedUser] = React.useState<UserDto | null>(null);
  const [tempPassword, setTempPassword] = React.useState<string | null>(null);
  const [issuingPassword, setIssuingPassword] = React.useState(false);
  const [copied, setCopied] = React.useState(false);

  const form = useForm<UserFormValues>({
    resolver: zodResolver(userSchema),
    defaultValues: {
      fullName: '',
      email: '',
      phone: '',
      role: defaultRole,
    },
  });

  React.useEffect(() => {
    if (!open) return;
    setServerError(null);
    setCreatedUser(null);
    setTempPassword(null);
    setCopied(false);
    form.reset({
      fullName: user?.fullName ?? '',
      email: user?.email ?? '',
      phone: user?.phone ?? '',
      role: (user?.role === 'TEACHER' ? 'TEACHER' : user?.role === 'STUDENT' ? 'STUDENT' : defaultRole),
    });
  }, [open, user, defaultRole, form]);

  const handleSubmit = async (values: UserFormValues) => {
    setServerError(null);
    try {
      if (editing && user) {
        await usersApi.update(user.id, {
          fullName: values.fullName,
          email: values.email,
          phone: values.phone || undefined,
        });
        toast.success('Đã cập nhật thông tin tài khoản');
        onSaved?.();
        onOpenChange(false);
      } else {
        const res = await usersApi.create({
          fullName: values.fullName,
          email: values.email,
          phone: values.phone || undefined,
          role: values.role as Role,
        });
        setCreatedUser(res.data);
        toast.success('Đã tạo tài khoản mới');
        onSaved?.();
      }
    } catch (err) {
      setServerError(err instanceof Error ? err.message : 'Không thể lưu tài khoản');
    }
  };

  const handleRevealTempPassword = async () => {
    if (!createdUser) return;
    setIssuingPassword(true);
    setServerError(null);
    try {
      const res = await usersApi.resetPassword(createdUser.id);
      setTempPassword(res.data.tempPassword);
      toast.success('Đã cấp mật khẩu tạm để sao chép');
    } catch (err) {
      setServerError(err instanceof Error ? err.message : 'Không thể cấp mật khẩu tạm');
    } finally {
      setIssuingPassword(false);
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
          <DialogTitle>
            {createdUser
              ? 'Tạo tài khoản thành công'
              : editing
                ? 'Sửa thông tin tài khoản'
                : `Thêm ${form.watch('role') === 'TEACHER' ? 'giảng viên' : 'học viên'} mới`}
          </DialogTitle>
          <DialogDescription>
            {createdUser
              ? 'Hệ thống đã gửi email chào mừng kèm mật khẩu tạm và bật cờ bắt buộc đổi mật khẩu ở lần đăng nhập đầu.'
              : editing
                ? 'Cập nhật họ tên, email và số điện thoại liên hệ.'
                : 'Tài khoản mới sẽ tự sinh mật khẩu tạm và yêu cầu đổi mật khẩu lần đầu.'}
          </DialogDescription>
        </DialogHeader>

        {createdUser ? (
          <div className="mt-4 flex min-h-0 flex-1 flex-col">
            <DialogBody className="space-y-4">
            <div className="flex items-start gap-2.5 rounded-md border border-[#ABEFC6] bg-[#ECFDF3] p-3.5 text-sm text-[#067647]">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              <div>
                <div className="font-semibold">{createdUser.fullName}</div>
                <div className="text-xs opacity-90">{createdUser.email}</div>
              </div>
            </div>

            {serverError && (
              <div
                role="alert"
                className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                <span>{serverError}</span>
              </div>
            )}

            {tempPassword ? (
              <div className="rounded-md border border-border bg-muted/40 p-3.5 space-y-2">
                <div className="text-xs font-medium text-muted-foreground">
                  Mật khẩu tạm (chỉ hiển thị tại đây để sao chép):
                </div>
                <div className="flex items-center justify-between gap-2 rounded-md border border-border bg-card px-3 py-2">
                  <code className="font-mono text-base font-bold tracking-wider text-foreground">
                    {tempPassword}
                  </code>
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
              </div>
            ) : (
              <div className="rounded-md border border-border bg-muted/40 p-3.5 space-y-2.5">
                <p className="text-xs text-muted-foreground">
                  Mật khẩu tạm đã được gửi qua email của người dùng. Nếu cần gửi trực tiếp qua Zalo/tin nhắn, bấm nút dưới đây để tạo và hiển thị mật khẩu tạm ngay:
                </p>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="w-full"
                  disabled={issuingPassword}
                  onClick={() => void handleRevealTempPassword()}
                >
                  {issuingPassword ? (
                    <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                  ) : (
                    <KeyRound className="h-4 w-4" aria-hidden="true" />
                  )}
                  Tạo &amp; hiện mật khẩu tạm để sao chép
                </Button>
              </div>
            )}
            </DialogBody>

            <DialogFooter>
              <Button type="button" className="w-full" onClick={() => onOpenChange(false)}>
                Đóng
              </Button>
            </DialogFooter>
          </div>
        ) : (
          <Form {...form}>
            <form onSubmit={form.handleSubmit(handleSubmit)} className="mt-4 flex min-h-0 flex-1 flex-col" noValidate>
              <DialogBody className="space-y-4">
              {serverError && (
                <div
                  role="alert"
                  className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2.5 text-sm text-destructive"
                >
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                  <span>{serverError}</span>
                </div>
              )}

              {!editing && (
                <div className="space-y-1.5">
                  <Label>Vai trò</Label>
                  <div className="grid grid-cols-2 gap-2">
                    {(['STUDENT', 'TEACHER'] as const).map((r) => {
                      const active = form.watch('role') === r;
                      return (
                        <button
                          key={r}
                          type="button"
                          onClick={() => form.setValue('role', r)}
                          className={cn(
                            'rounded-md border px-3 py-2 text-xs font-semibold transition-colors cursor-pointer',
                            active
                              ? 'border-primary bg-primary text-primary-foreground'
                              : 'border-border bg-card text-foreground hover:bg-accent'
                          )}
                        >
                          {r === 'STUDENT' ? 'Học viên' : 'Giảng viên'}
                        </button>
                      );
                    })}
                  </div>
                </div>
              )}

              <FormField
                control={form.control}
                name="fullName"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Họ và tên *</FormLabel>
                    <FormControl>
                      <Input {...field} placeholder="Ví dụ: Nguyễn Văn An" />
                    </FormControl>
                    <FormMessage />
                  </FormItem>
                )}
              />

              <FormField
                control={form.control}
                name="email"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Email *</FormLabel>
                    <FormControl>
                      <Input {...field} type="email" placeholder="an.nguyen@celehub.vn" />
                    </FormControl>
                    <FormMessage />
                  </FormItem>
                )}
              />

              <FormField
                control={form.control}
                name="phone"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Số điện thoại</FormLabel>
                    <FormControl>
                      <Input {...field} type="tel" placeholder="0912345678" />
                    </FormControl>
                    <FormMessage />
                  </FormItem>
                )}
              />
              </DialogBody>

              <DialogFooter>
                <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                  Hủy
                </Button>
                <Button type="submit" disabled={form.formState.isSubmitting}>
                  {form.formState.isSubmitting && (
                    <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                  )}
                  {editing ? 'Lưu thay đổi' : 'Tạo tài khoản'}
                </Button>
              </DialogFooter>
            </form>
          </Form>
        )}
      </DialogContent>
    </Dialog>
  );
}
