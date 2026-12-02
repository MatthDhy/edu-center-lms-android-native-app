export const WEEKDAYS = ['Thứ 2', 'Thứ 3', 'Thứ 4', 'Thứ 5', 'Thứ 6', 'Thứ 7', 'Chủ nhật'];

const VN_TZ = 'Asia/Ho_Chi_Minh';

function parseDate(value?: string | Date | null): Date | null {
  if (!value) return null;
  const d = value instanceof Date ? value : new Date(value);
  return Number.isNaN(d.getTime()) ? null : d;
}

function getVnParts(d: Date) {
  const fmt = new Intl.DateTimeFormat('en-GB', {
    timeZone: VN_TZ,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  });
  const parts = fmt.formatToParts(d);
  const map: Record<string, string> = {};
  for (const p of parts) {
    if (p.type !== 'literal') map[p.type] = p.value;
  }
  return map;
}

export function fmtDateTime(s?: string | Date | null): string {
  const d = parseDate(s);
  if (!d) return '—';
  const p = getVnParts(d);
  return `${p.hour}:${p.minute} · ${p.day}/${p.month}/${p.year}`;
}

export function fmtDate(s?: string | Date | null): string {
  const d = parseDate(s);
  if (!d) return '—';
  const p = getVnParts(d);
  return `${p.day}/${p.month}/${p.year}`;
}

export function fmtTime(s?: string | Date | null): string {
  const d = parseDate(s);
  if (!d) return '';
  const p = getVnParts(d);
  return `${p.hour}:${p.minute}`;
}

export function fmtMoney(n?: number | null): string {
  return `${Number(n ?? 0).toLocaleString('vi-VN')} ₫`;
}

/** Date -> "yyyy-MM-dd" theo giờ máy (không dùng toISOString vì đổi sang UTC). */
export function toIsoDate(d: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

/** "2026-11-02T18:00:00" -> "2026-11-02T18:00" cho <input type="datetime-local">. */
export function toInputDateTime(s?: string | null): string {
  return s ? s.slice(0, 16) : '';
}

export function mondayOf(date: Date): Date {
  const d = new Date(date.getFullYear(), date.getMonth(), date.getDate());
  const dow = (d.getDay() + 6) % 7;
  d.setDate(d.getDate() - dow);
  return d;
}

export function addDays(date: Date, n: number): Date {
  const d = new Date(date.getFullYear(), date.getMonth(), date.getDate());
  d.setDate(d.getDate() + n);
  return d;
}

export function formatVietnameseToday(): string {
  const now = new Date();
  const weekday = new Intl.DateTimeFormat('vi-VN', {
    timeZone: VN_TZ,
    weekday: 'long',
  }).format(now);
  const capitalized = weekday.charAt(0).toUpperCase() + weekday.slice(1);
  return `${capitalized}, ${fmtDate(now)}`;
}

export function getGreetingByHour(): string {
  const hour = Number(
    new Intl.DateTimeFormat('en-GB', {
      timeZone: VN_TZ,
      hour: '2-digit',
      hour12: false,
    }).format(new Date())
  );
  if (hour < 12) return 'Chào buổi sáng';
  if (hour < 18) return 'Chào buổi chiều';
  return 'Chào buổi tối';
}
