/** เอกสารใด ๆ ที่มีผู้ออก — ใบแจ้งหนี้/ใบเสร็จใช้ issuer*, ใบเสนอราคาใช้ seller* */
export interface OwnedDocument {
  taxId?: string | null;
  name?: string | null;
}

/** ตัวเลือกผู้ออกหนึ่งรายในตัวกรองของแดชบอร์ด */
export interface OwnerOption {
  key: string;
  label: string;
}

const digits = (v: string | null | undefined) => (v ?? '').replace(/\D/g, '');
const normalize = (v: string | null | undefined) => (v ?? '').trim().replace(/\s+/g, ' ').toLowerCase();

/**
 * จัดเอกสารเป็นกลุ่มตามผู้ออก — กติกาเดียวกับ DocumentOwner ฝั่ง backend ที่ใช้รันเลขเอกสาร:
 * มีเลขผู้เสียภาษีจับกลุ่มด้วยเลข ไม่มีจับด้วยชื่อ (ไม่สนช่องว่างซ้ำ/ตัวพิมพ์เล็กใหญ่)
 * เอกสารที่ไม่ได้ใส่เลขแต่ชื่อตรงกับผู้ออกที่มีเลข ถูกรวมเข้ากลุ่มนั้น — ผู้ออกรายเดียวไม่แตกเป็น 2 ตัวเลือก
 * เอกสารหนึ่งใบอยู่กลุ่มเดียวเสมอ ยอดของทุกกลุ่มรวมกันจึงเท่ากับ "ทั้งหมด"
 */
export function groupByOwner(docs: OwnedDocument[]): {
  options: OwnerOption[];
  keyOf: (doc: OwnedDocument) => string;
} {
  const taxIdByName = new Map<string, string>();
  for (const d of docs) {
    const taxId = digits(d.taxId);
    const name = normalize(d.name);
    if (taxId && name && !taxIdByName.has(name)) taxIdByName.set(name, taxId);
  }

  const keyOf = (d: OwnedDocument): string => {
    const taxId = digits(d.taxId) || taxIdByName.get(normalize(d.name));
    return taxId ? `t:${taxId}` : `n:${normalize(d.name)}`;
  };

  // ชื่อที่แสดง = ชื่อบนเอกสารใบแรกที่เจอของกลุ่ม (รายการมาเรียงใหม่สุดก่อน จึงเป็นชื่อล่าสุด)
  const groups = new Map<string, OwnerOption>();
  for (const d of docs) {
    const key = keyOf(d);
    if (!groups.has(key)) groups.set(key, { key, label: (d.name ?? '').trim().replace(/\s+/g, ' ') || 'ไม่ระบุผู้ออก' });
  }

  const options = [...groups.values()].sort((a, b) => a.label.localeCompare(b.label, 'th'));

  // ชื่อเดียวกันแต่เลขผู้เสียภาษีต่างกัน (เช่น พิมพ์เลขผิดในบางใบ) — ต่อท้ายด้วยเลข ให้แยกออกว่าเป็นคนละกลุ่ม
  const sameLabel = new Map<string, number>();
  for (const o of options) sameLabel.set(o.label, (sameLabel.get(o.label) ?? 0) + 1);
  for (const o of options) {
    if ((sameLabel.get(o.label) ?? 0) > 1 && o.key.startsWith('t:')) o.label += ` · ${o.key.slice(2)}`;
  }

  return { options, keyOf };
}
