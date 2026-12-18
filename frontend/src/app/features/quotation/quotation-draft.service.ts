import { Injectable, signal } from '@angular/core';
import { AutoFilledNumbers } from '../../shared/document/auto-number';

/**
 * เก็บค่าฟอร์มใบเสนอราคาไว้ชั่วคราว (ในหน่วยความจำ)
 * เพื่อคงข้อมูลเมื่อผู้ใช้กดกลับมาหน้ากรอกข้อมูลหลังจากไปหน้าอื่น
 */
@Injectable({ providedIn: 'root' })
export class QuotationDraftService {
  private readonly _draft = signal<Record<string, unknown> | null>(null);

  /** เลขที่ใบเสนอราคาใน draft ที่ระบบเติมให้ — เปลี่ยนผู้เสนอราคาแล้วเติมเลขใหม่ทับได้ */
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
