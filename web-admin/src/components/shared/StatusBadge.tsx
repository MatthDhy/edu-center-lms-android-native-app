import { cn } from '@/lib/cn';

type BadgeTone =
  | 'success'
  | 'warning'
  | 'info'
  | 'danger'
  | 'neutral'
  | 'lavender'
  | 'amber';

const TONE_CLASSES: Record<BadgeTone, string> = {
  success: 'bg-[#ECFDF3] text-[#067647] border-[#ABEFC6]',
  warning: 'bg-[#FFFAEB] text-[#B54708] border-[#FEDF89]',
  info: 'bg-[#EFF8FF] text-[#175CD3] border-[#B2DDFF]',
  danger: 'bg-[#FEF3F2] text-[#B42318] border-[#FECDCA]',
  neutral: 'bg-[#F4F4F5] text-[#3F3F46] border-[#E4E4E7]',
  lavender: 'bg-[#F4F3FF] text-[#5925DC] border-[#D9D6FE]',
  amber: 'bg-[#FFFAEB] text-[#B54708] border-[#FEDF89]',
};

const STATUS_META: Record<string, { label: string; tone: BadgeTone }> = {
  PAID: { label: 'Đã đóng', tone: 'success' },
  ACTIVE: { label: 'Đang hoạt động', tone: 'success' },
  APPROVED: { label: 'Đã duyệt', tone: 'success' },
  PUBLISHED: { label: 'Đã xuất bản', tone: 'success' },
  PRESENT: { label: 'Có mặt', tone: 'success' },
  GRADED: { label: 'Đã chấm', tone: 'success' },
  RESOLVED: { label: 'Đã đối soát', tone: 'success' },
  DONE: { label: 'Đã hoàn thành', tone: 'success' },
  COMPLETED: { label: 'Đã hoàn thành', tone: 'success' },

  UNPAID: { label: 'Chưa đóng', tone: 'warning' },
  PENDING: { label: 'Chờ xử lý', tone: 'warning' },
  DRAFT: { label: 'Bản nháp', tone: 'warning' },
  LATE: { label: 'Đi muộn', tone: 'warning' },
  SUBMITTED: { label: 'Chờ chấm', tone: 'warning' },
  NOT_READY: { label: 'Chưa duyệt', tone: 'warning' },

  SCHEDULED: { label: 'Sắp diễn ra', tone: 'info' },
  EXCUSED: { label: 'Có phép', tone: 'info' },
  MCQ: { label: 'Phần I · Trắc nghiệm', tone: 'info' },
  VIETQR: { label: 'VietQR', tone: 'info' },
  IN_PROGRESS: { label: 'Đang làm', tone: 'info' },

  OVERDUE: { label: 'Quá hạn', tone: 'danger' },
  LOCKED: { label: 'Đã khóa', tone: 'danger' },
  REJECTED: { label: 'Từ chối', tone: 'danger' },
  CANCELED: { label: 'Đã hủy', tone: 'danger' },
  ABSENT: { label: 'Vắng mặt', tone: 'danger' },
  DEBT: { label: 'Còn công nợ', tone: 'danger' },

  CLOSED: { label: 'Đã đóng', tone: 'neutral' },
  IGNORED: { label: 'Đã bỏ qua', tone: 'neutral' },
  CASH: { label: 'Tiền mặt', tone: 'neutral' },
  NOT_STARTED: { label: 'Chưa làm', tone: 'neutral' },
  NO_BILL: { label: 'Chưa có hóa đơn', tone: 'neutral' },

  TRUE_FALSE: { label: 'Phần II · Đúng/Sai', tone: 'lavender' },
  SHORT_ANSWER: { label: 'Phần III · Trả lời ngắn', tone: 'amber' },
  PRACTICE: { label: 'Ôn tập', tone: 'info' },
  EXAM: { label: 'Kiểm tra', tone: 'lavender' },

  NB: { label: 'NB · Nhận biết', tone: 'info' },
  TH: { label: 'TH · Thông hiểu', tone: 'success' },
  VD: { label: 'VD · Vận dụng', tone: 'warning' },
  VDC: { label: 'VDC · Vận dụng cao', tone: 'danger' },

  URGENT: { label: 'Gấp', tone: 'danger' },
  WARNING: { label: 'Nhắc hạn', tone: 'warning' },
  SOON: { label: 'Sắp hạn', tone: 'warning' },
  NORMAL: { label: 'Còn hạn', tone: 'info' },
};

export interface StatusBadgeProps {
  status: string;
  label?: string;
  tone?: BadgeTone;
  className?: string;
}

export function StatusBadge({ status, label, tone, className }: StatusBadgeProps) {
  const meta = STATUS_META[status.toUpperCase()];
  const resolvedTone = tone ?? meta?.tone ?? 'neutral';
  const resolvedLabel = label ?? meta?.label ?? status;

  return (
    <span
      className={cn(
        'inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium whitespace-nowrap',
        TONE_CLASSES[resolvedTone],
        className
      )}
    >
      {resolvedLabel}
    </span>
  );
}
