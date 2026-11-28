import { HttpParams } from '@angular/common/http';
import { AbstractControl } from '@angular/forms';
import { EMPTY, Observable, Subscription, catchError, debounceTime, distinctUntilChanged, map, merge, startWith, switchMap } from 'rxjs';

/**
 * คำนำหน้า/เลขเริ่มต้นแบบที่ใช้มาตลอด — ผู้ออก/ผู้เสนอราคาที่ยังไม่ได้ตั้งเองใช้ค่านี้
 * ต้องตรงกับค่าเริ่มต้นใน backend (Issuer.DEFAULT_* / Quoter.DEFAULT_*)
 * ใบเสร็จเริ่ม PS-032 เพราะระบบเดิมออกไปถึง PS-031 แล้ว
 */
export const DEFAULT_NUMBERING = {
  invoicePrefix: '',
  invoiceStart: 1,
  receiptPrefix: 'PS-',
  receiptStart: 32,
  quotationPrefix: 'PSPO-',
  quotationStart: 1,
};

/** คำนำหน้าเลขที่ที่ใช้ได้: ตัวอักษร (ไทย/อังกฤษ) ตัวเลข และ - / . _ ไม่เกิน 20 ตัว ไม่มีช่องว่าง — ตรงกับ backend */
export const NUMBER_PREFIX_PATTERN = /^[\p{L}\p{M}\p{N}._/-]{0,20}$/u;

/** ตัวอย่างเลขที่ใบแรก เช่น ('PS-', 32) → PS-032 · ('', 1) → 001 */
export function numberPreview(prefix: string | null | undefined, start: unknown): string {
  const n = Math.max(1, Math.floor(Number(start) || 1));
  return (prefix ?? '').trim() + String(n).padStart(3, '0');
}

/** เจ้าของเลขรันเอกสาร — ผู้ออก (ใบแจ้งหนี้ / ใบเสร็จ) หรือผู้เสนอราคา (ใบเสนอราคา) */
export interface NumberOwner {
  taxId: string;
  name: string;
}

/** พารามิเตอร์ของ next-number(s): issuerTaxId / issuerName หรือ sellerTaxId / sellerName — ส่งเฉพาะช่องที่มีค่า */
export function ownerParams(prefix: 'issuer' | 'seller', owner: NumberOwner): HttpParams {
  let params = new HttpParams();
  if (owner.taxId) params = params.set(`${prefix}TaxId`, owner.taxId);
  if (owner.name) params = params.set(`${prefix}Name`, owner.name);
  return params;
}

/**
 * เลขที่เอกสารรันแยกตามผู้ออก/ผู้เสนอราคา (backend: document/DocumentOwner)
 * ขอเลขถัดไปของเจ้าของเอกสารตอนเปิดฟอร์ม และทุกครั้งที่ชื่อ/เลขผู้เสียภาษีเปลี่ยน (หน่วง 400ms ไม่ยิงทุกตัวอักษร)
 * แล้วเติมเฉพาะช่องที่ยังว่าง หรือยังเป็นเลขที่ระบบเติมให้รอบก่อน — เลขที่ผู้ใช้พิมพ์เองหรือมาจาก draft ไม่ถูกทับ
 * ใช้เฉพาะโหมดสร้างใหม่ (ใบที่บันทึกแล้วห้ามเปลี่ยนเลขเอง)
 */
export function autoNumberByOwner<K extends string>(
  owner: { name: AbstractControl<string>; taxId: AbstractControl<string> },
  fields: Record<K, AbstractControl<string>>,
  fetch: (owner: NumberOwner) => Observable<Record<K, string>>,
): Subscription {
  /** เลขที่ระบบเติมให้ล่าสุดของแต่ละช่อง — ยังตรงกับค่าในช่องแปลว่าผู้ใช้ยังไม่ได้แก้ เติมเลขใหม่ทับได้ */
  const filled: Partial<Record<K, string>> = {};
  const current = (): NumberOwner => ({
    name: (owner.name.value ?? '').trim(),
    taxId: (owner.taxId.value ?? '').replace(/\D/g, ''),
  });
  return merge(owner.name.valueChanges, owner.taxId.valueChanges)
    .pipe(
      debounceTime(400),
      startWith(null),
      map(current),
      distinctUntilChanged((a, b) => a.name === b.name && a.taxId === b.taxId),
      // เปลี่ยนผู้ออกระหว่างรอคำตอบ → ทิ้งคำตอบของรายก่อน · ล้มเหลวก็ไม่เป็นไร ยังกรอกเองได้
      switchMap((o) => fetch(o).pipe(catchError(() => EMPTY))),
    )
    .subscribe((next) => {
      for (const key of Object.keys(fields) as K[]) {
        const control = fields[key];
        const value = (control.value ?? '').trim();
        if (next[key] && (!value || value === filled[key])) {
          control.setValue(next[key]);
          filled[key] = next[key];
        }
      }
    });
}
