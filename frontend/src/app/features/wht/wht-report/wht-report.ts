import { Component, computed, inject, input, numberAttribute, signal } from '@angular/core';
import { Icon } from '../../../shared/icon/icon';
import { NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';
import { WhtCertificate, WhtService } from '../wht.service';
import { Spinner } from '../../../shared/spinner/spinner';
import { DocumentPage } from '../../../shared/document/document-page';
import { formatDateBE } from '../../../shared/date-format';
import {
  WHT_CONDITIONS, WHT_FORM_TYPES, certificateRow, incomeTypeLabel, issueDateParts, payeeAddressLine, payeeFullName,
  rateLabel, taxIdGroups,
} from '../wht-options';

/** 1 บรรทัดในตารางเงินได้ของฟอร์ม 50 ทวิ */
interface DocLine {
  /** ข้อความ — {blank} = ช่องจุดสั้นกลางบรรทัด · {fill} = ช่องจุดยาวถึงท้ายคอลัมน์ */
  text: string;
  /** ระยะเยื้องเป็น px (วัดเทียบจากฟอร์มต้นฉบับ) */
  indent: number;
  /** บรรทัดที่มีเส้นจุดให้กรอกวันที่ / จำนวนเงิน / ภาษี */
  entry: boolean;
  /** ข้อความที่กรอกในช่อง {fill} (ข้อ 6 "อื่น ๆ (ระบุ)") */
  note?: string;
  value?: { date: string; amount: number; tax: number };
}

const L = (text: string, indent: number, entry: boolean): DocLine => ({ text, indent, entry });

/** ข้อ 1–4 ของฟอร์ม — ระบบนี้ไม่ได้กรอกข้อเหล่านี้ แต่ต้องพิมพ์ไว้ครบให้เหมือนแบบฟอร์มของกรมสรรพากร */
const STATIC_LINES: DocLine[] = [
  L('1. เงินเดือน ค่าจ้าง เบี้ยเลี้ยง โบนัส ฯลฯ ตามมาตรา 40 (1)', 0, true),
  L('2. ค่าธรรมเนียม ค่านายหน้า ฯลฯ ตามมาตรา 40 (2)', 0, true),
  L('3. ค่าแห่งลิขสิทธิ์ ฯลฯ ตามมาตรา 40 (3)', 0, true),
  L('4. (ก) ดอกเบี้ย ฯลฯ ตามมาตรา 40 (4) (ก)', 0, true),
  L('(ข) เงินปันผล เงินส่วนแบ่งกำไร ฯลฯ ตามมาตรา 40 (4) (ข)', 14, false),
  L('(1) กรณีผู้ได้รับเงินปันผลได้รับเครดิตภาษี โดยจ่ายจาก', 34, false),
  L('กำไรสุทธิของกิจการที่ต้องเสียภาษีเงินได้นิติบุคคลในอัตราดังนี้', 56, false),
  L('(1.1) อัตราร้อยละ 30 ของกำไรสุทธิ', 56, true),
  L('(1.2) อัตราร้อยละ 25 ของกำไรสุทธิ', 56, true),
  L('(1.3) อัตราร้อยละ 20 ของกำไรสุทธิ', 56, true),
  L('(1.4) อัตราอื่น ๆ (ระบุ){blank} ของกำไรสุทธิ', 56, true),
  L('(2) กรณีผู้ได้รับเงินปันผลไม่ได้รับเครดิตภาษี เนื่องจากจ่ายจาก', 34, false),
  L('(2.1) กำไรสุทธิของกิจการที่ได้รับยกเว้นภาษีเงินได้นิติบุคคล', 56, true),
  L('(2.2) เงินปันผลหรือเงินส่วนแบ่งของกำไรที่ได้รับยกเว้นไม่ต้องนำมารวม', 56, false),
  L('คำนวณเป็นรายได้เพื่อเสียภาษีเงินได้นิติบุคคล', 90, true),
  L('(2.3) กำไรสุทธิส่วนที่ได้หักผลขาดทุนสุทธิยกมาไม่เกิน 5 ปี', 56, false),
  L('ก่อนรอบระยะเวลาบัญชีปีปัจจุบัน', 90, true),
  L('(2.4) กำไรที่รับรู้ทางบัญชีโดยวิธีส่วนได้เสีย (equity method)', 56, true),
  L('(2.5) อื่น ๆ (ระบุ){fill}', 56, true),
];

/** ข้อ 5 กินพื้นที่ 4 บรรทัด — ตัวเลขลงบรรทัดสุดท้ายแบบฟอร์มที่กรอกจริง */
const ROW5_TEXT = [
  '5. การจ่ายเงินได้ที่ต้องหักภาษี ณ ที่จ่าย ตามคำสั่งกรมสรรพากรที่ออกตามมาตรา',
  '3 เตรส เช่น รางวัล ส่วนลดหรือประโยชน์ใด ๆ เนื่องจากการส่งเสริมการขาย รางวัล',
  'ในการประกวด การแข่งขัน การชิงโชค ค่าแสดงของนักแสดงสาธารณะ ค่าจ้าง',
  'ทำของ ค่าโฆษณา ค่าเช่า ค่าขนส่ง ค่าบริการ ค่าเบี้ยประกันวินาศภัย ฯลฯ',
];

@Component({
  selector: 'app-wht-report',
  imports: [RouterLink, Spinner, NgTemplateOutlet, Icon],
  templateUrl: './wht-report.html',
  // เส้นจุดให้กรอก (วันที่ / บาท / สตางค์) — ใช้คลาสเดียวกันทุกช่อง ไม่ให้เส้นทึบที่คั่นบาท|สตางค์กลายเป็นเส้นจุดไปด้วย
  styles: ['.wht-dots { border-bottom: 1px dotted #000; }'],
  host: { class: 'block', '(document:keydown.escape)': 'closePreview()' },
})
export class WhtReport extends DocumentPage {
  private service = inject(WhtService);

  readonly id = input(0, { transform: numberAttribute });

  protected readonly cert = signal<WhtCertificate | null>(null);
  protected readonly loading = signal(true);
  protected readonly errorMsg = signal<string | null>(null);

  protected readonly formTypes = WHT_FORM_TYPES;
  protected readonly conditions = WHT_CONDITIONS;
  protected readonly taxIdGroups = taxIdGroups;
  /** เลขประจำตัวผู้เสียภาษีอากรแบบเก่า (10 หลัก) — ช่องว่างไว้ตามฟอร์ม */
  protected readonly oldTinGroups = [[' '], [' ', ' ', ' ', ' '], [' ', ' ', ' ', ' '], [' ']];

  // ---- การ์ดสรุปบนมือถือ ----
  protected readonly incomeTypeLabel = incomeTypeLabel;
  protected readonly payDate = formatDateBE;
  protected readonly formLabel = computed(() => {
    const f = WHT_FORM_TYPES.find((x) => x.value === this.cert()?.formType);
    return f ? `${f.label}${f.suffix ? ' ' + f.suffix : ''}` : '';
  });

  /** "อัตรา 3%" · "ไม่หัก ณ ที่จ่าย" · "อัตราก้าวหน้า" */
  protected rateText(rate: string): string {
    if (rate === 'NONE') return rateLabel(rate);
    if (rate === 'PROGRESSIVE') return 'อัตราก้าวหน้า';
    return `อัตรา ${rate}%`;
  }

  protected readonly payeeName = computed(() => payeeFullName(this.cert() ?? {}));
  protected readonly payeeAddress = computed(() => payeeAddressLine(this.cert() ?? {}));
  protected readonly issued = computed(() => issueDateParts(this.cert()?.issueDate));

  /** เงื่อนไขที่ติ๊กในช่อง "ผู้จ่ายเงิน" — ทุกเงื่อนไขที่มีในรายการ */
  protected readonly usedConditions = computed(() => new Set((this.cert()?.items ?? []).map((i) => i.condition)));

  /** บรรทัดทั้งหมดของตารางเงินได้ พร้อมตัวเลขที่ลงในข้อ 5 / ข้อ 6 */
  protected readonly lines = computed<DocLine[]>(() => {
    const items = this.cert()?.items ?? [];
    const toValue = (it: WhtCertificate['items'][number]) => ({
      date: formatDateBE(it.payDate),
      amount: it.amount,
      tax: it.tax,
    });

    // ข้อ 5: k รายการใช้ k บรรทัดสุดท้ายของข้อ 5 (เกิน 4 รายการ → ต่อบรรทัดเพิ่มด้านล่าง)
    const row5Items = items.filter((i) => certificateRow(i.incomeType) === 5).map(toValue);
    const row5: DocLine[] = ROW5_TEXT.map((t, i) => L(t, i === 0 ? 0 : 14, i === ROW5_TEXT.length - 1));
    const start = Math.max(0, row5.length - row5Items.length);
    row5Items.forEach((v, n) => {
      const idx = start + n;
      if (idx < row5.length) row5[idx] = { ...row5[idx], entry: true, value: v };
      else row5.push({ text: '', indent: 14, entry: true, value: v });
    });

    // ข้อ 6: อื่น ๆ (ระบุ) — รายการแรกอยู่บรรทัดของข้อ 6 ที่เหลือต่อบรรทัดละรายการ
    const row6Items = items.filter((i) => certificateRow(i.incomeType) === 6);
    const row6: DocLine[] = row6Items.length
      ? row6Items.map((it, n) => ({
          text: n === 0 ? '6. อื่น ๆ (ระบุ){fill}' : '{fill}',
          indent: n === 0 ? 0 : 56,
          entry: true,
          note: it.incomeNote ?? '',
          value: toValue(it),
        }))
      : [L('6. อื่น ๆ (ระบุ){fill}', 0, true)];

    return [...STATIC_LINES, ...row5, ...row6];
  });

  /**
   * ความสูงบรรทัดในตาราง — ฟอร์มปกติมี 24 บรรทัด × 19px พอดีหน้า A4
   * ข้อ 5 เกิน 4 รายการ / ข้อ 6 หลายรายการจะเพิ่มบรรทัด → บีบบรรทัดให้รวมแล้วสูงเท่าเดิม ไม่ล้นไปหน้าที่ 2
   */
  protected readonly lineHeight = computed(() => Math.min(19, Math.floor((24 * 19 * 10) / this.lines().length) / 10));

  constructor() {
    super();
    queueMicrotask(() => this.load());
  }

  private load(): void {
    const id = this.id();
    if (!id) {
      this.loading.set(false);
      this.errorMsg.set('ไม่พบรหัสหนังสือรับรอง');
      return;
    }
    this.service.get(id).subscribe({
      next: (c) => {
        this.cert.set(c);
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.errorMsg.set('โหลดหนังสือรับรองการหักภาษี ณ ที่จ่ายไม่สำเร็จ');
      },
    });
  }

  /** ตัดข้อความบรรทัดเป็นส่วน ๆ ตามตัวแทนช่องจุด */
  protected segments(text: string): { kind: 'text' | 'blank' | 'fill'; text: string }[] {
    return text
      .split(/(\{blank\}|\{fill\})/)
      .filter((s) => s !== '')
      .map((s) =>
        s === '{blank}' ? { kind: 'blank', text: '' } : s === '{fill}' ? { kind: 'fill', text: '' } : { kind: 'text', text: s },
      );
  }

  /** 2,500.00 → ["2,500", "00"] — ฟอร์มแยกช่องบาทกับสตางค์ */
  protected splitMoney(v: number | null | undefined): [string, string] {
    const [b, s] = this.money(v).split('.');
    return [b, s ?? '00'];
  }

  /** ชื่อไฟล์แบบที่ผู้ใช้ตั้งเอง: "นาย สมชาย ใจดี 21-10-69" (ชื่อผู้ถูกหักภาษี + วันที่ออก พ.ศ. 2 หลัก) */
  protected fileBaseName(): string {
    const c = this.cert();
    if (!c) return `50ทวิ-${this.id()}`;
    const [y, m, d] = c.issueDate.split('-');
    const shortBE = String((Number(y) + 543) % 100).padStart(2, '0');
    return DocumentPage.docFileName(`${this.payeeName()} ${d}-${m}-${shortBE}`, null, null);
  }

  protected async downloadPdf(): Promise<void> {
    if (this.pdfLoading()) return;
    this.errorMsg.set(null);
    try {
      await this.exportPdf('wht-doc', ['ฉบับที่ 1', 'ฉบับที่ 2']);
    } catch {
      this.errorMsg.set('สร้าง PDF ไม่สำเร็จ');
    }
  }
}
