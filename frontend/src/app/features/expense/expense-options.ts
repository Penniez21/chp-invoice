import { BE_OFFSET } from '../../shared/date-format';
import { VatMode } from '../../shared/document/vat';
import { ExpenseCategory } from './expense.service';

/**
 * หมวดรายจ่ายของงานรับเหมา — ไอคอนช่วยให้แตะเลือกบนมือถือได้เร็ว
 * short = ป้ายบนปุ่มหมวดในหน้ากรอก (ปุ่มกว้าง ~72px บนมือถือ ชื่อเต็มจะตัดกลางคำ เช่น "เครื่อง|มือ")
 */
export const EXPENSE_CATEGORIES: { value: ExpenseCategory; label: string; short: string; icon: string }[] = [
  { value: 'MATERIAL', label: 'ค่าวัสดุ', short: 'วัสดุ', icon: '🧱' },
  { value: 'LABOR', label: 'ค่าแรง', short: 'ค่าแรง', icon: '👷' },
  { value: 'TRANSPORT', label: 'ค่าขนส่ง', short: 'ขนส่ง', icon: '🚚' },
  { value: 'EQUIPMENT', label: 'ค่าเช่าเครื่องมือ', short: 'เช่าเครื่องมือ', icon: '🛠️' },
  { value: 'FUEL', label: 'ค่าน้ำมัน/เดินทาง', short: 'น้ำมัน', icon: '⛽' },
  { value: 'FOOD', label: 'ค่าอาหาร/เบี้ยเลี้ยง', short: 'อาหาร', icon: '🍱' },
  { value: 'UTILITY', label: 'ค่าน้ำ-ไฟ', short: 'น้ำ-ไฟ', icon: '💡' },
  { value: 'OTHER', label: 'อื่น ๆ', short: 'อื่น ๆ', icon: '📦' },
];

/**
 * VAT ของรายจ่าย — 7% เสมอ ผู้ใช้เลือกแค่ว่ายอดที่กรอกรวม VAT มาแล้วหรือยัง
 * ป้ายสั้นกว่าในเอกสาร เพราะปุ่มเรียง 3 ช่องในแถวเดียวบนมือถือ
 */
export const EXPENSE_VAT_MODES: { value: VatMode; label: string; hint: string }[] = [
  { value: 'NONE', label: 'ไม่มี VAT', hint: 'รายจ่ายนี้ไม่มีภาษีมูลค่าเพิ่ม' },
  { value: 'INCLUDED', label: 'รวม VAT แล้ว', hint: 'ยอดที่กรอกรวม VAT 7% อยู่แล้ว — ถอดออกมาแสดงให้' },
  { value: 'EXCLUDED', label: 'ยังไม่รวม VAT', hint: 'บวก VAT 7% เพิ่มจากยอดที่กรอก' },
];

export function vatModeOf(m: VatMode | null | undefined) {
  return EXPENSE_VAT_MODES.find((x) => x.value === m) ?? EXPENSE_VAT_MODES[0];
}

export function categoryOf(c: ExpenseCategory | null | undefined) {
  return EXPENSE_CATEGORIES.find((x) => x.value === c) ?? EXPENSE_CATEGORIES[EXPENSE_CATEGORIES.length - 1];
}

export const THAI_MONTHS = [
  'มกราคม', 'กุมภาพันธ์', 'มีนาคม', 'เมษายน', 'พฤษภาคม', 'มิถุนายน',
  'กรกฎาคม', 'สิงหาคม', 'กันยายน', 'ตุลาคม', 'พฤศจิกายน', 'ธันวาคม',
];
export const THAI_MONTHS_SHORT = ['ม.ค.', 'ก.พ.', 'มี.ค.', 'เม.ย.', 'พ.ค.', 'มิ.ย.', 'ก.ค.', 'ส.ค.', 'ก.ย.', 'ต.ค.', 'พ.ย.', 'ธ.ค.'];
const THAI_WEEKDAYS = ['อา.', 'จ.', 'อ.', 'พ.', 'พฤ.', 'ศ.', 'ส.'];

/** ปี ค.ศ. → พ.ศ. */
export const be = (year: number) => year + BE_OFFSET;

/** "2026-11-05" → "พฤ. 5 พ.ย. 2569" */
export function dayLabel(iso: string): string {
  const [y, m, d] = iso.split('-').map(Number);
  const wd = new Date(y, m - 1, d).getDay();
  return `${THAI_WEEKDAYS[wd]} ${d} ${THAI_MONTHS_SHORT[m - 1]} ${be(y)}`;
}

/** วันที่ตามเวลาเครื่อง (ไม่ใช่ UTC) — หลังเที่ยงคืนไทยแต่ก่อน 7 โมงเช้า toISOString จะได้วันก่อนหน้า */
export function todayIso(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export function money(v: number | null | undefined): string {
  return (v ?? 0).toLocaleString('th-TH', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}
