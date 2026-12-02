import { http } from '../http';
import type {
  BillDto,
  BillStatus,
  CourseFinanceDetailDto,
  FinanceOverviewDto,
  PageResponse,
  ReceiptDto,
  UnmatchedStatus,
  UnmatchedTxnDto,
} from '../types';

export const financeApi = {
  overview: (month: string) =>
    http.get<FinanceOverviewDto>('/api/admin/finance/overview', { params: { month } }),

  courseDetail: (courseId: number, month: string) =>
    http.get<CourseFinanceDetailDto>(`/api/admin/finance/courses/${courseId}`, {
      params: { month },
    }),

  bills: (params?: { status?: BillStatus; courseId?: number; search?: string }) =>
    http.get<BillDto[]>('/api/admin/tuition/bills', { params }),

  createBills: (payload: {
    courseId: number;
    studentIds?: number[];
    title: string;
    amount?: number;
    dueDate?: string;
  }) => http.post<{ created: number; skipped: number }>('/api/admin/tuition/bills', payload),

  confirmCash: (billId: number) =>
    http.post<BillDto>(`/api/admin/tuition/bills/${billId}/confirm-cash`),

  deleteBill: (billId: number) => http.delete<void>(`/api/admin/tuition/bills/${billId}`),

  simulatePayment: (payload: { transferContent: string; amount?: number }) =>
    http.post<unknown>('/api/admin/tuition/simulate-payment', payload),

  sendMonthlyReminder: () => http.post<unknown>('/api/admin/tuition/send-monthly-reminder'),

  receipt: (paymentId: number) => http.get<ReceiptDto>(`/api/tuition/receipts/${paymentId}`),

  unmatched: (params?: { status?: UnmatchedStatus; page?: number; size?: number }) =>
    http.get<PageResponse<UnmatchedTxnDto>>('/api/admin/tuition/unmatched', { params }),

  resolveUnmatched: (id: number, payload: { billId: number; note?: string }) =>
    http.post<UnmatchedTxnDto>(`/api/admin/tuition/unmatched/${id}/resolve`, payload),

  ignoreUnmatched: (id: number, payload: { note?: string }) =>
    http.post<UnmatchedTxnDto>(`/api/admin/tuition/unmatched/${id}/ignore`, payload),
};
