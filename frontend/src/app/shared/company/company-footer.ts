import { Component, input } from '@angular/core';
import { Icon } from '../icon/icon';

/** ชื่อบริษัทบนแถบท้ายจอ — ผู้ใช้อนุญาตให้อยู่ในโค้ด (repo สาธารณะ) เหมือนแอป ps-photo-flow */
export const COMPANY = {
  nameTh: 'บริษัท พีเอส พรหมวัฒนโสภา จำกัด',
  nameEn: 'PS PHROMWATTHANASOPA CO., LTD.',
} as const;

/**
 * แถบท้ายจอประจำบริษัท (แบบเดียวกับ ps-photo-flow แต่ใช้สีธีมของแอปนี้)
 * ซ้าย: ตรา PS + ชื่อบริษัทไทย/อังกฤษ · ขวา: ลิขสิทธิ์ (ปี พ.ศ.) + ปุ่มกลับขึ้นด้านบน
 * ความสูงคงที่ — มือถือ 2 แถว จอ md ขึ้นไป 1 แถว · ชื่อยาวตัดด้วย … ไม่ดันความสูง
 * มุมโค้ง/ระยะขอบให้คนเรียกกำหนด (ในแอปเป็นแผงลอยมุมโค้ง · หน้า login เต็มขอบจอ)
 */
@Component({
  selector: 'app-company-footer',
  imports: [Icon],
  host: { class: 'company-footer block print:hidden', role: 'contentinfo', 'aria-label': 'ข้อมูลบริษัท' },
  template: `
    <div class="relative z-10 flex h-[5.5rem] flex-col justify-center gap-2 px-4 sm:px-5 md:h-16 md:flex-row md:items-center md:justify-between md:gap-6">
      <div class="flex min-w-0 items-center gap-3">
        <span class="company-mark h-8 md:h-9" aria-hidden="true"></span>
        <div class="min-w-0 leading-tight">
          <p class="truncate text-sm font-semibold">{{ company.nameTh }}</p>
          <p class="truncate text-[10.5px] font-medium tracking-[0.08em] opacity-90">{{ company.nameEn }}</p>
        </div>
      </div>
      <div class="flex min-w-0 items-center justify-between gap-3 text-xs md:justify-end">
        <span class="truncate opacity-90">© {{ year }} สงวนลิขสิทธิ์</span>
        @if (backToTop()) {
          <button type="button" (click)="toTop()" title="กลับขึ้นด้านบน" aria-label="กลับขึ้นด้านบน"
                  class="grid h-8 w-8 shrink-0 place-items-center rounded-full bg-white/15 transition hover:bg-white/25">
            <app-icon name="arrowUp" [size]="16" [stroke]="2.2" />
          </button>
        }
      </div>
    </div>
  `,
})
export class CompanyFooter {
  /** ปุ่มกลับขึ้นด้านบน — หน้า login สั้นอยู่แล้วไม่ต้องมี */
  readonly backToTop = input(false);

  protected readonly company = COMPANY;
  protected readonly year = new Date().getFullYear() + 543;

  protected toTop(): void {
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }
}
