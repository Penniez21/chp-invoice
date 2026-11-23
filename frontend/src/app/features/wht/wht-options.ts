import { lineSatang, percentOf, baht } from '../../shared/money';
import { BE_OFFSET } from '../../shared/date-format';
import { WhtCondition, WhtFormType, WhtIncomeType, WhtPayee } from './wht.service';

/**
 * ตัวเลือกของหน้ากรอกหนังสือรับรองการหักภาษี ณ ที่จ่าย — ลำดับและข้อความตามหน้ากรอก ภ.ง.ด.3 ของกรมสรรพากร
 * (ภาพหน้าจอจากผู้ใช้) ค่าที่ส่ง backend เป็นรหัสภาษาอังกฤษ ดู backend wht/WhtIncomeType
 */
export const WHT_INCOME_TYPES: { value: WhtIncomeType; label: string }[] = [
  { value: 'PROF_FINE_ARTS', label: 'วิชาชีพอิสระ - ประณีตศิลปกรรม' },
  { value: 'PROF_ACCOUNTING', label: 'วิชาชีพอิสระ - การบัญชี' },
  { value: 'PROF_ARCHITECTURE', label: 'วิชาชีพอิสระ - สถาปัตยกรรม' },
  { value: 'PROF_ENGINEERING', label: 'วิชาชีพอิสระ - วิศวกรรม' },
  { value: 'PROF_MEDICAL', label: 'วิชาชีพอิสระ - การประกอบโรคศิลปะ' },
  { value: 'PROF_LAW', label: 'วิชาชีพอิสระ - วิชากฎหมาย' },
  { value: 'SERVICE', label: 'ค่าบริการอื่นที่ไม่ใช่ค่าบริการ โรงแรม ภัตตาคารและค่าเบี้ยประกันชีวิต' },
  { value: 'TRANSPORT', label: 'ค่าขนส่งที่ไม่ใช่ขนส่งสาธารณะ' },
  { value: 'PROMOTION_PRIZE', label: 'รางวัลส่วนลด หรือประโยชน์จากการส่งเสริมการขาย' },
  { value: 'ADVERTISING', label: 'ค่าโฆษณา' },
  { value: 'FOREIGN_PERFORMER', label: 'ค่านักแสดงสาธารณะที่มีภูมิลำเนาอยู่ในต่างประเทศ' },
  { value: 'CONTEST_PRIZE', label: 'รางวัลการประกวด/แข่งขัน/ชิงโชค' },
  { value: 'HIRE_OF_WORK', label: 'ค่าจ้างทำของ' },
  { value: 'RENTAL', label: 'การให้เช่าทรัพย์สิน' },
  { value: 'OTHER', label: 'อื่นๆ' },
];

export function incomeTypeLabel(t: WhtIncomeType | null | undefined): string {
  return WHT_INCOME_TYPES.find((x) => x.value === t)?.label ?? '';
}

/**
 * ข้อที่พิมพ์บนหนังสือรับรอง 50 ทวิ: ทุกประเภทในรายการเป็นเงินได้ที่หักตามคำสั่งกรมสรรพากรที่ออกตามมาตรา 3 เตรส
 * → ข้อ 5 (ฟอร์มยกตัวอย่างไว้เอง: ค่าจ้างทำของ ค่าโฆษณา ค่าเช่า ค่าขนส่ง ค่าบริการ รางวัล ฯลฯ)
 * ยกเว้น "อื่นๆ" → ข้อ 6 "อื่น ๆ (ระบุ)" ตามข้อความที่กรอก
 */
export function certificateRow(t: WhtIncomeType): 5 | 6 {
  return t === 'OTHER' ? 6 : 5;
}

/** อัตราภาษี (ร้อยละ) ตามหน้ากรอก ภ.ง.ด.3 */
export const WHT_RATES: { value: string; label: string }[] = [
  { value: '0.5', label: '0.5' },
  { value: '0.75', label: '0.75' },
  { value: '1', label: '1' },
  { value: '2', label: '2' },
  { value: '3', label: '3' },
  { value: '5', label: '5' },
  { value: '10', label: '10' },
  { value: '15', label: '15' },
  { value: 'NONE', label: 'ไม่หัก ณ ที่จ่าย' },
  { value: 'PROGRESSIVE', label: 'ก้าวหน้า' },
];

export function rateLabel(rate: string): string {
  return WHT_RATES.find((r) => r.value === rate)?.label ?? rate;
}

/** ภาษีที่หัก (บาท) — กติกาเดียวกับ backend: เงินได้ × อัตรา ÷ 100 ปัด HALF_UP · ไม่หัก = 0 · ก้าวหน้า = ที่กรอก */
export function taxFor(amount: unknown, rate: string, entered: unknown): number {
  if (rate === 'NONE' || !rate) return 0;
  const amountSatang = lineSatang(amount, 1);
  if (rate === 'PROGRESSIVE') return baht(lineSatang(entered, 1));
  return baht(percentOf(amountSatang, rate));
}

export const WHT_CONDITIONS: { value: WhtCondition; label: string; no: number }[] = [
  { value: 'WITHHOLD', label: 'หัก ณ ที่จ่าย', no: 1 },
  { value: 'ALWAYS', label: 'ออกให้ตลอดไป', no: 2 },
  { value: 'ONCE', label: 'ออกให้ครั้งเดียว', no: 3 },
];

/** ช่องติ๊กแบบ ภ.ง.ด. บนหนังสือรับรอง — เรียงแถวละ 4 / 3 ตามฟอร์มจริง */
export const WHT_FORM_TYPES: { value: WhtFormType; no: number; label: string; suffix?: string }[] = [
  { value: 'PND1A', no: 1, label: 'ภ.ง.ด.1ก' },
  { value: 'PND1A_SPECIAL', no: 2, label: 'ภ.ง.ด.1ก', suffix: 'พิเศษ' },
  { value: 'PND2', no: 3, label: 'ภ.ง.ด.2' },
  { value: 'PND3', no: 4, label: 'ภ.ง.ด.3' },
  { value: 'PND2A', no: 5, label: 'ภ.ง.ด.2ก' },
  { value: 'PND3A', no: 6, label: 'ภ.ง.ด.3ก' },
  { value: 'PND53', no: 7, label: 'ภ.ง.ด.53' },
];

/** คำนำหน้าชื่อที่ใช้บ่อย — พิมพ์คำอื่นเองได้ */
export const PAYEE_TITLES = ['นาย', 'นาง', 'นางสาว', 'เด็กชาย', 'เด็กหญิง', 'ดร.', 'ว่าที่ร้อยตรี'];

const BANGKOK = 'กรุงเทพมหานคร';

/** ชื่อผู้ถูกหักภาษีแบบที่พิมพ์บนหนังสือรับรอง เช่น "นาย สมชาย ใจดี" */
export function payeeFullName(p: Partial<WhtPayee>): string {
  return [p.payeeTitle, p.payeeFirstName, p.payeeMiddleName, p.payeeLastName]
    .map((s) => (s ?? '').trim())
    .filter(Boolean)
    .join(' ');
}

/**
 * ที่อยู่ผู้ถูกหักภาษีบรรทัดเดียว เรียงตามคำแนะนำใต้ช่องที่อยู่ของฟอร์ม
 * (ชื่ออาคาร/หมู่บ้าน ห้องเลขที่ ชั้นที่ เลขที่ ตรอก/ซอย หมู่ที่ ถนน ตำบล/แขวง อำเภอ/เขต จังหวัด)
 * กรุงเทพฯ ใช้ แขวง/เขต (ชื่อเขตในชุดข้อมูลมีคำว่า "เขต" นำหน้าอยู่แล้ว) จังหวัดอื่นใช้ ตำบล/อำเภอ/จังหวัด
 */
export function payeeAddressLine(p: Partial<WhtPayee>): string {
  const t = (s: string | null | undefined) => (s ?? '').trim();
  const bkk = t(p.addrProvince) === BANGKOK;
  const district = t(p.addrDistrict);
  const parts = [
    t(p.addrBuilding) && `อาคาร${t(p.addrBuilding)}`,
    t(p.addrRoom) && `ห้อง ${t(p.addrRoom)}`,
    t(p.addrFloor) && `ชั้น ${t(p.addrFloor)}`,
    t(p.addrVillage) && `หมู่บ้าน${t(p.addrVillage)}`,
    t(p.addrNo),
    t(p.addrMoo) && `หมู่ ${t(p.addrMoo)}`,
    t(p.addrSoi) && `ซอย${t(p.addrSoi)}`,
    t(p.addrYaek) && `แยก${t(p.addrYaek)}`,
    t(p.addrRoad) && `ถนน${t(p.addrRoad)}`,
    t(p.addrSubdistrict) && `${bkk ? 'แขวง' : 'ตำบล'}${t(p.addrSubdistrict)}`,
    district && (bkk ? (district.startsWith('เขต') ? district : `เขต${district}`) : `อำเภอ${district}`),
    t(p.addrProvince) && (bkk ? BANGKOK : `จังหวัด${t(p.addrProvince)}`),
    t(p.addrPostcode),
  ];
  return parts.filter(Boolean).join(' ');
}

const THAI_MONTHS_SHORT = ['ม.ค.', 'ก.พ.', 'มี.ค.', 'เม.ย.', 'พ.ค.', 'มิ.ย.', 'ก.ค.', 'ส.ค.', 'ก.ย.', 'ต.ค.', 'พ.ย.', 'ธ.ค.'];

/** วันที่ออกหนังสือรับรองแยก 3 ส่วน แบบที่กรอกในฟอร์มจริง: 21 / ต.ค. / 2569 */
export function issueDateParts(iso: string | null | undefined): { d: string; m: string; y: string } {
  if (!iso) return { d: '', m: '', y: '' };
  const [y, m, d] = iso.split('-');
  return { d: String(Number(d)), m: THAI_MONTHS_SHORT[Number(m) - 1] ?? '', y: String(Number(y) + BE_OFFSET) };
}

/** เลข 13 หลักแยกช่องตามฟอร์ม: 1-4-5-2-1 (เช่น 0-3255-67000-96-8) */
export function taxIdGroups(id: string | null | undefined): string[][] {
  const digits = (id ?? '').replace(/\D/g, '').padEnd(13, ' ').slice(0, 13).split('');
  const sizes = [1, 4, 5, 2, 1];
  const out: string[][] = [];
  let i = 0;
  for (const s of sizes) {
    out.push(digits.slice(i, i + s));
    i += s;
  }
  return out;
}
