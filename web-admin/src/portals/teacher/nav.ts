import type { LucideIcon } from 'lucide-react';
import {
  BookOpen,
  CalendarDays,
  CalendarOff,
  ClipboardList,
  FilePenLine,
  Home,
} from 'lucide-react';

export interface TeacherNavItem {
  label: string;
  to: string;
  icon: LucideIcon;
  end?: boolean;
}

export const TEACHER_NAV_ITEMS: TeacherNavItem[] = [
  { label: 'Hôm nay', to: '/teacher', icon: Home, end: true },
  { label: 'Lớp của tôi', to: '/teacher/courses', icon: BookOpen },
  { label: 'Chấm bài', to: '/teacher/grading', icon: FilePenLine },
  { label: 'Quiz & Kho đề', to: '/teacher/quizzes', icon: ClipboardList },
  { label: 'Đơn xin nghỉ', to: '/teacher/leave', icon: CalendarOff },
  { label: 'Lịch dạy & Lương', to: '/teacher/schedule', icon: CalendarDays },
];
