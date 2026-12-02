import * as React from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { AlertCircle, Loader2 } from 'lucide-react';
import { toast } from 'sonner';
import { z } from 'zod';
import { coursesApi } from '@/api/endpoints/courses';
import type { CourseDto, CourseStatus, UserDto } from '@/api/types';
import { Button } from '@/components/ui/button';
import {
  Dialog,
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
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Textarea } from '@/components/ui/textarea';

const courseSchema = z.object({
  courseName: z
    .string()
    .trim()
    .min(1, 'Tên lớp không được để trống')
    .max(150, 'Tên lớp tối đa 150 ký tự'),
  teacherId: z.string().min(1, 'Phải chọn giảng viên phụ trách'),
  tuitionFee: z.coerce
    .number({ invalid_type_error: 'Học phí phải là số' })
    .min(0, 'Học phí không hợp lệ'),
  totalSessions: z.string().optional(),
  status: z.enum(['ACTIVE', 'CLOSED']),
  description: z.string().max(2000, 'Mô tả tối đa 2000 ký tự').optional(),
});

type CourseFormValues = z.infer<typeof courseSchema>;

interface CourseFormModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  course?: CourseDto | null;
  teachers: UserDto[];
  onSaved?: () => void;
}

export function CourseFormModal({
  open,
  onOpenChange,
  course,
  teachers,
  onSaved,
}: CourseFormModalProps) {
  const editing = Boolean(course);
  const [serverError, setServerError] = React.useState<string | null>(null);

  const form = useForm<CourseFormValues>({
    resolver: zodResolver(courseSchema),
    defaultValues: {
      courseName: '',
      teacherId: '',
      tuitionFee: 0,
      totalSessions: '',
      status: 'ACTIVE',
      description: '',
    },
  });

  React.useEffect(() => {
    if (!open) return;
    setServerError(null);
    form.reset({
      courseName: course?.courseName ?? '',
      teacherId: course ? String(course.teacherId) : '',
      tuitionFee: course?.tuitionFee ?? 0,
      totalSessions: course?.totalSessions != null ? String(course.totalSessions) : '',
      status: course?.status ?? 'ACTIVE',
      description: course?.description ?? '',
    });
  }, [open, course, form]);

  const onSubmit = async (values: CourseFormValues) => {
    setServerError(null);
    const sessionsNum =
      values.totalSessions && values.totalSessions.trim() !== ''
        ? Number(values.totalSessions)
        : undefined;
    if (sessionsNum !== undefined && (!Number.isFinite(sessionsNum) || sessionsNum < 1)) {
      form.setError('totalSessions', { message: 'Tổng số buổi phải lớn hơn 0' });
      return;
    }

    try {
      if (editing && course) {
        await coursesApi.update(course.id, {
          courseName: values.courseName,
          teacherId: Number(values.teacherId),
          tuitionFee: values.tuitionFee,
          totalSessions: sessionsNum ?? null,
          status: values.status as CourseStatus,
          description: values.description?.trim() ?? '',
        });
        toast.success('Đã cập nhật thông tin lớp học');
      } else {
        await coursesApi.create({
          courseName: values.courseName,
          teacherId: Number(values.teacherId),
          tuitionFee: values.tuitionFee,
          totalSessions: sessionsNum,
          description: values.description?.trim() ?? '',
        });
        toast.success('Đã tạo lớp học mới');
      }
      onSaved?.();
      onOpenChange(false);
    } catch (err) {
      setServerError(err instanceof Error ? err.message : 'Không thể lưu lớp học');
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>{editing ? 'Sửa thông tin lớp học' : 'Tạo lớp học mới'}</DialogTitle>
          <DialogDescription>
            {editing
              ? 'Cập nhật tên lớp, giảng viên phụ trách, học phí hoặc trạng thái.'
              : 'Thiết lập thông tin lớp học và gán giảng viên phụ trách.'}
          </DialogDescription>
        </DialogHeader>

        <Form {...form}>
          <form onSubmit={form.handleSubmit(onSubmit)} className="mt-4 space-y-4" noValidate>
            {serverError && (
              <div
                role="alert"
                className="flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2.5 text-sm text-destructive"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                <span>{serverError}</span>
              </div>
            )}

            <FormField
              control={form.control}
              name="courseName"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Tên lớp học *</FormLabel>
                  <FormControl>
                    <Input {...field} placeholder="Ví dụ: Toán 12A1" />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />

            <FormField
              control={form.control}
              name="teacherId"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Giảng viên phụ trách *</FormLabel>
                  <Select value={field.value} onValueChange={field.onChange}>
                    <SelectTrigger>
                      <SelectValue placeholder="-- Chọn giảng viên --" />
                    </SelectTrigger>
                    <SelectContent>
                      {teachers.map((t) => (
                        <SelectItem key={t.id} value={String(t.id)}>
                          {t.fullName} ({t.email})
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  <FormMessage />
                </FormItem>
              )}
            />

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <FormField
                control={form.control}
                name="tuitionFee"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Học phí (VNĐ)</FormLabel>
                    <FormControl>
                      <Input {...field} type="number" min={0} step={1000} placeholder="1500000" />
                    </FormControl>
                    <FormMessage />
                  </FormItem>
                )}
              />

              <FormField
                control={form.control}
                name="totalSessions"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Tổng số buổi dự kiến</FormLabel>
                    <FormControl>
                      <Input {...field} type="number" min={1} placeholder="36" />
                    </FormControl>
                    <FormMessage />
                  </FormItem>
                )}
              />
            </div>

            {editing && (
              <FormField
                control={form.control}
                name="status"
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Trạng thái lớp</FormLabel>
                    <Select value={field.value} onValueChange={field.onChange}>
                      <SelectTrigger>
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="ACTIVE">Đang hoạt động (ACTIVE)</SelectItem>
                        <SelectItem value="CLOSED">Đã đóng (CLOSED)</SelectItem>
                      </SelectContent>
                    </Select>
                    <FormMessage />
                  </FormItem>
                )}
              />
            )}

            <FormField
              control={form.control}
              name="description"
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Mô tả</FormLabel>
                  <FormControl>
                    <Textarea {...field} rows={3} placeholder="Mục tiêu khóa học, đối tượng..." />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />

            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                Hủy
              </Button>
              <Button type="submit" disabled={form.formState.isSubmitting}>
                {form.formState.isSubmitting && (
                  <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                )}
                {editing ? 'Lưu thay đổi' : 'Tạo lớp học'}
              </Button>
            </DialogFooter>
          </form>
        </Form>
      </DialogContent>
    </Dialog>
  );
}
