import * as React from 'react';
import { useForm } from 'react-hook-form';
import { Navigate, useNavigate, useSearchParams } from 'react-router-dom';
import { zodResolver } from '@hookform/resolvers/zod';
import { AlertCircle, ArrowLeft, KeyRound, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { z } from 'zod';
import { authApi } from '@/api/endpoints/auth';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import {
  Form,
  FormControl,
  FormField,
  FormItem,
  FormLabel,
  FormMessage,
} from '@/components/ui/form';
import { Input } from '@/components/ui/input';
import { getPortalHome, useAuth } from './AuthProvider';

const forcedSchema = z
  .object({
    newPassword: z.string().min(6, 'Mật khẩu mới phải có ít nhất 6 ký tự'),
    confirmPassword: z.string().min(1, 'Vui lòng xác nhận mật khẩu mới'),
  })
  .refine((d) => d.newPassword === d.confirmPassword, {
    path: ['confirmPassword'],
    message: 'Mật khẩu xác nhận không khớp',
  });

const normalSchema = z
  .object({
    oldPassword: z.string().min(1, 'Vui lòng nhập mật khẩu hiện tại'),
    newPassword: z.string().min(6, 'Mật khẩu mới phải có ít nhất 6 ký tự'),
    confirmPassword: z.string().min(1, 'Vui lòng xác nhận mật khẩu mới'),
  })
  .refine((d) => d.newPassword === d.confirmPassword, {
    path: ['confirmPassword'],
    message: 'Mật khẩu xác nhận không khớp',
  });

type NormalValues = z.infer<typeof normalSchema>;

export function ChangePasswordPage() {
  const { isAuthenticated, user, mustChangePassword, refreshMe, setUserState, logout } = useAuth();
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const [serverError, setServerError] = React.useState<string | null>(null);

  const isForced = searchParams.get('forced') === '1' || mustChangePassword;

  React.useEffect(() => {
    document.documentElement.dataset.portal = user?.role === 'TEACHER' ? 'teacher' : 'admin';
  }, [user?.role]);

  const form = useForm<NormalValues>({
    resolver: zodResolver(isForced ? forcedSchema : normalSchema) as never,
    defaultValues: {
      oldPassword: '',
      newPassword: '',
      confirmPassword: '',
    },
  });

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" replace />;
  }

  const onSubmit = async (values: NormalValues) => {
    setServerError(null);
    try {
      if (isForced) {
        await authApi.forceChangePassword(values.newPassword);
      } else {
        await authApi.changePassword(values.oldPassword, values.newPassword);
      }
      const updated = await refreshMe();
      if (!updated && user) {
        setUserState({ ...user, mustChangePassword: false });
      }
      toast.success('Đổi mật khẩu thành công');
      navigate(getPortalHome(user.role), { replace: true });
    } catch (err) {
      setServerError(err instanceof Error ? err.message : 'Không thể đổi mật khẩu');
    }
  };

  return (
    <div className="min-h-screen bg-background flex items-center justify-center px-4 py-10">
      <div className="w-full max-w-md space-y-4">
        {!isForced && (
          <Button
            variant="ghost"
            size="sm"
            onClick={() => navigate(getPortalHome(user.role))}
          >
            <ArrowLeft className="h-4 w-4" aria-hidden="true" />
            Quay lại cổng làm việc
          </Button>
        )}

        <Card>
          <CardHeader>
            <div className="mb-2 flex h-10 w-10 items-center justify-center rounded-md bg-primary text-primary-foreground">
              <KeyRound className="h-5 w-5" aria-hidden="true" />
            </div>
            <CardTitle>
              {isForced ? 'Bắt buộc đổi mật khẩu lần đầu' : 'Đổi mật khẩu tài khoản'}
            </CardTitle>
            <CardDescription>
              {isForced
                ? 'Tài khoản của bạn đang dùng mật khẩu tạm. Hãy thiết lập mật khẩu mới để tiếp tục.'
                : `Đang đăng nhập với tài khoản ${user.email}`}
            </CardDescription>
          </CardHeader>
          <CardContent>
            {serverError && (
              <div
                role="alert"
                className="mb-4 flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2.5 text-sm text-destructive"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                <span>{serverError}</span>
              </div>
            )}

            <Form {...form}>
              <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4" noValidate>
                {!isForced && (
                  <FormField
                    control={form.control}
                    name="oldPassword"
                    render={({ field }) => (
                      <FormItem>
                        <FormLabel>Mật khẩu hiện tại</FormLabel>
                        <FormControl>
                          <Input
                            {...field}
                            type="password"
                            autoComplete="current-password"
                            placeholder="Nhập mật khẩu hiện tại"
                          />
                        </FormControl>
                        <FormMessage />
                      </FormItem>
                    )}
                  />
                )}

                <FormField
                  control={form.control}
                  name="newPassword"
                  render={({ field }) => (
                    <FormItem>
                      <FormLabel>Mật khẩu mới</FormLabel>
                      <FormControl>
                        <Input
                          {...field}
                          type="password"
                          autoComplete="new-password"
                          placeholder="Tối thiểu 6 ký tự"
                        />
                      </FormControl>
                      <FormMessage />
                    </FormItem>
                  )}
                />

                <FormField
                  control={form.control}
                  name="confirmPassword"
                  render={({ field }) => (
                    <FormItem>
                      <FormLabel>Xác nhận mật khẩu mới</FormLabel>
                      <FormControl>
                        <Input
                          {...field}
                          type="password"
                          autoComplete="new-password"
                          placeholder="Nhập lại mật khẩu mới"
                        />
                      </FormControl>
                      <FormMessage />
                    </FormItem>
                  )}
                />

                <div className="flex flex-col gap-2 pt-2">
                  <Button type="submit" className="w-full" disabled={form.formState.isSubmitting}>
                    {form.formState.isSubmitting && (
                      <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                    )}
                    Cập nhật mật khẩu
                  </Button>
                  {isForced && (
                    <Button
                      type="button"
                      variant="outline"
                      className="w-full"
                      onClick={() => void logout()}
                    >
                      Đăng xuất tài khoản khác
                    </Button>
                  )}
                </div>
              </form>
            </Form>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
