import type { LucideIcon } from 'lucide-react';
import {
  Banknote,
  BookOpen,
  CalendarClock,
  CalendarDays,
  ClipboardCheck,
  FileCheck2,
  GraduationCap,
  LayoutDashboard,
  Megaphone,
  School,
  Users,
  Wallet,
} from 'lucide-react';

export interface AdminNavItem {
  label: string;
  to: string;
  icon: LucideIcon;
  end?: boolean;
}

export interface AdminNavGroup {
  title: string;
  items: AdminNavItem[];
}

export const ADMIN_NAV_GROUPS: AdminNavGroup[] = [
  {
    title: 'Tổng quan',
    items: [{ label: 'Tổng quan', to: '/admin', icon: LayoutDashboard, end: true }],
  },
  {
    title: 'Vận hành',
    items: [
      { label: 'Học viên', to: '/admin/students', icon: GraduationCap },
      { label: 'Giảng viên', to: '/admin/teachers', icon: Users },
      { label: 'Lớp học', to: '/admin/courses', icon: School },
      { label: 'Khung chương trình', to: '/admin/curriculum', icon: BookOpen },
      { label: 'Thời khóa biểu', to: '/admin/timetable', icon: CalendarDays },
      { label: 'Điểm danh', to: '/admin/attendance', icon: ClipboardCheck },
      { label: 'Xin nghỉ & học bù', to: '/admin/leave', icon: CalendarClock },
      { label: 'Bài tập & Quiz', to: '/admin/assessments', icon: FileCheck2 },
    ],
  },
  {
    title: 'Tài chính',
    items: [
      { label: 'Học phí', to: '/admin/finance', icon: Wallet },
      { label: 'Bảng lương', to: '/admin/payroll', icon: Banknote },
    ],
  },
  {
    title: 'Truyền thông',
    items: [{ label: 'Thông báo', to: '/admin/broadcasts', icon: Megaphone }],
  },
];
