import { http } from '../http';
import type { MyPayrollDto, PayrollItemDto, PayrollPeriodDto, PayrollRateDto } from '../types';

export const payrollApi = {
  rates: () => http.get<PayrollRateDto[]>('/api/admin/payroll/rates'),

  setRate: (teacherId: number, payload: { hourlyRate: number; effectiveFrom?: string }) =>
    http.put<void>(`/api/admin/teachers/${teacherId}/rate`, payload),

  generate: (month?: string) =>
    http.post<{ periodId: number; month: string; items: number; skippedNoRate: number }>(
      '/api/admin/payroll/generate',
      null,
      { params: month ? { month } : undefined }
    ),

  view: (month?: string) =>
    http.get<PayrollPeriodDto>('/api/admin/payroll', {
      params: month ? { month } : undefined,
    }),

  items: (month?: string, teacherId?: number) =>
    http.get<PayrollItemDto[]>('/api/admin/payroll/items', {
      params: { month, teacherId },
    }),

  approve: (periodId: number) =>
    http.patch<void>(`/api/admin/payroll/${periodId}/approve`),

  mine: (month?: string) =>
    http.get<MyPayrollDto>('/api/payroll', {
      params: month ? { month } : undefined,
    }),
};
