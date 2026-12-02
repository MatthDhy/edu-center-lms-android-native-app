const pad = (n: number) => String(n).padStart(2, '0');

/** "YYYY-MM" theo giờ địa phương. */
export function currentMonth(): string {
  const d = new Date();
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}`;
}

/** "2026-12" -> "12/26" cho biểu đồ doanh thu. */
export function formatShortMonth(month: string): string {
  if (!month || !month.includes('-')) return month;
  const [year, m] = month.split('-');
  return `${m}/${year.slice(-2)}`;
}

/** 1500000 -> "1,5tr" ; 250000 -> "250k" */
export function shortMoney(v?: number | null): string {
  const n = Number(v ?? 0);
  if (n >= 1e9) return `${(n / 1e9).toFixed(1).replace('.', ',')}tỷ`;
  if (n >= 1e6) return `${(n / 1e6).toFixed(1).replace('.', ',').replace(/,0$/, '')}tr`;
  if (n >= 1e3) return `${Math.round(n / 1e3)}k`;
  return String(n);
}

export function downloadBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}
