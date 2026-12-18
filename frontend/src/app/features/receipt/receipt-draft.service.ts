import { Injectable, signal } from '@angular/core';
import { AutoFilledNumbers } from '../../shared/document/auto-number';

/**
 * เก็บค่าฟอร์มใบเสร็จรับเงินไว้ชั่วคราว (ในหน่วยความจำ)
 * เพื่อคงข้อมูลเมื่อผู้ใช้กดกลับมาหน้ากรอกข้อมูลหลังจากไปหน้าสรุป
 */
@Injectable({ providedIn: 'root' })
export class ReceiptDraftService {
  private readonly _draft = signal<Record<string, unknown> | null>(null);

  /** เลขที่ใบเสร็จ/เลข PO ใน draft ที่ระบบเติมให้ — เปลี่ยนผู้ออกแล้วเติมเลขใหม่ทับได้ */
  readonly autoNumbers = new AutoFilledNumbers();

  save(value: Record<string, unknown>): void {
    this._draft.set(value);
  }

  get(): Record<string, unknown> | null {
    return this._draft();
  }

  clear(): void {
    this._draft.set(null);
    this.autoNumbers.clear();
  }
}
