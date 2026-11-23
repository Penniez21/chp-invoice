import { Injectable, signal } from '@angular/core';

/**
 * เก็บค่าฟอร์มหนังสือรับรองการหักภาษี ณ ที่จ่ายไว้ชั่วคราว (ในหน่วยความจำ)
 * เพื่อคงข้อมูลเมื่อผู้ใช้ออกจากหน้ากรอกแล้วกลับมาก่อนบันทึก
 */
@Injectable({ providedIn: 'root' })
export class WhtDraftService {
  private readonly _draft = signal<Record<string, unknown> | null>(null);

  save(value: Record<string, unknown>): void {
    this._draft.set(value);
  }

  get(): Record<string, unknown> | null {
    return this._draft();
  }

  clear(): void {
    this._draft.set(null);
  }
}
