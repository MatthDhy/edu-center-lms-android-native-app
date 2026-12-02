import * as React from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, ArrowLeft, KeyRound, Loader2, Mail, ShieldCheck } from 'lucide-react';
import { toast } from 'sonner';
import { authApi } from '@/api/endpoints/auth';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';

type Step = 'REQUEST' | 'VERIFY' | 'RESET';

export function ForgotPasswordPage() {
  const navigate = useNavigate();
  const [step, setStep] = React.useState<Step>('REQUEST');
  const [email, setEmail] = React.useState('');
  const [otp, setOtp] = React.useState('');
  const [resetToken, setResetToken] = React.useState('');
  const [newPassword, setNewPassword] = React.useState('');
  const [confirmPassword, setConfirmPassword] = React.useState('');
  const [submitting, setSubmitting] = React.useState(false);
  const [error, setError] = React.useState<string | null>(null);

  React.useEffect(() => {
    document.documentElement.dataset.portal = 'admin';
  }, []);

  const handleRequestOtp = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!email.trim()) {
      setError('Vui lòng nhập địa chỉ email');
      return;
    }
    setSubmitting(true);
    try {
      await authApi.forgotRequest(email.trim());
      toast.success('Nếu email tồn tại, mã OTP đã được gửi');
      setStep('VERIFY');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể gửi mã OTP');
    } finally {
      setSubmitting(false);
    }
  };

  const handleVerifyOtp = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!otp.trim()) {
      setError('Vui lòng nhập mã OTP');
      return;
    }
    setSubmitting(true);
    try {
      const res = await authApi.forgotVerify(email.trim(), otp.trim());
      setResetToken(res.data.resetToken);
      toast.success('Xác thực OTP thành công');
      setStep('RESET');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Mã OTP không hợp lệ hoặc đã hết hạn');
    } finally {
      setSubmitting(false);
    }
  };

  const handleResetPassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (newPassword.length < 6) {
      setError('Mật khẩu mới phải có ít nhất 6 ký tự');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('Mật khẩu xác nhận không khớp');
      return;
    }
    setSubmitting(true);
    try {
      await authApi.forgotReset(resetToken, newPassword);
      toast.success('Đặt lại mật khẩu thành công, hãy đăng nhập lại');
      navigate('/login', { replace: true });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể đặt lại mật khẩu');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen bg-background flex items-center justify-center px-4 py-10">
      <div className="w-full max-w-md space-y-4">
        <Link
          to="/login"
          className="inline-flex items-center gap-1.5 text-sm font-medium text-muted-foreground hover:text-foreground"
        >
          <ArrowLeft className="h-4 w-4" aria-hidden="true" />
          Quay lại đăng nhập
        </Link>

        <Card>
          <CardHeader>
            <div className="mb-2 flex h-10 w-10 items-center justify-center rounded-md bg-primary text-primary-foreground">
              {step === 'REQUEST' ? (
                <Mail className="h-5 w-5" aria-hidden="true" />
              ) : step === 'VERIFY' ? (
                <ShieldCheck className="h-5 w-5" aria-hidden="true" />
              ) : (
                <KeyRound className="h-5 w-5" aria-hidden="true" />
              )}
            </div>
            <CardTitle>Quên mật khẩu</CardTitle>
            <CardDescription>
              {step === 'REQUEST' && 'Bước 1/3: Nhập email tài khoản để nhận mã xác thực OTP.'}
              {step === 'VERIFY' && 'Bước 2/3: Nhập mã OTP đã được gửi về email của bạn.'}
              {step === 'RESET' && 'Bước 3/3: Thiết lập mật khẩu mới cho tài khoản.'}
            </CardDescription>
          </CardHeader>
          <CardContent>
            {error && (
              <div
                role="alert"
                className="mb-4 flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2.5 text-sm text-destructive"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                <span>{error}</span>
              </div>
            )}

            {step === 'REQUEST' && (
              <form onSubmit={handleRequestOtp} className="space-y-4">
                <div className="space-y-1.5">
                  <Label htmlFor="forgot-email">Email</Label>
                  <Input
                    id="forgot-email"
                    type="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="ten@celehub.vn"
                    autoComplete="email"
                  />
                </div>
                <Button type="submit" className="w-full" disabled={submitting}>
                  {submitting && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                  Gửi mã OTP
                </Button>
              </form>
            )}

            {step === 'VERIFY' && (
              <form onSubmit={handleVerifyOtp} className="space-y-4">
                <div className="space-y-1.5">
                  <Label htmlFor="forgot-otp">Mã OTP</Label>
                  <Input
                    id="forgot-otp"
                    value={otp}
                    onChange={(e) => setOtp(e.target.value)}
                    placeholder="Nhập mã OTP 6 chữ số"
                    className="tabular-nums tracking-widest"
                  />
                </div>
                <div className="flex gap-2">
                  <Button
                    type="button"
                    variant="outline"
                    onClick={() => setStep('REQUEST')}
                    disabled={submitting}
                  >
                    Đổi email
                  </Button>
                  <Button type="submit" className="flex-1" disabled={submitting}>
                    {submitting && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                    Xác thực OTP
                  </Button>
                </div>
              </form>
            )}

            {step === 'RESET' && (
              <form onSubmit={handleResetPassword} className="space-y-4">
                <div className="space-y-1.5">
                  <Label htmlFor="reset-pass">Mật khẩu mới</Label>
                  <Input
                    id="reset-pass"
                    type="password"
                    value={newPassword}
                    onChange={(e) => setNewPassword(e.target.value)}
                    placeholder="Tối thiểu 6 ký tự"
                    autoComplete="new-password"
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="reset-confirm">Xác nhận mật khẩu mới</Label>
                  <Input
                    id="reset-confirm"
                    type="password"
                    value={confirmPassword}
                    onChange={(e) => setConfirmPassword(e.target.value)}
                    placeholder="Nhập lại mật khẩu mới"
                    autoComplete="new-password"
                  />
                </div>
                <Button type="submit" className="w-full" disabled={submitting}>
                  {submitting && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
                  Đặt lại mật khẩu
                </Button>
              </form>
            )}
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
