import { Component, computed, inject, input, signal } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { InvoiceResponse, InvoiceService } from '../invoice/invoice.service';
import { QuotationResponse, QuotationService } from '../quotation/quotation.service';
import { ReceiptResponse, ReceiptService } from '../receipt/receipt.service';
import { InvoiceTable } from '../invoice/invoice-table/invoice-table';
import { QuotationTable } from '../quotation/quotation-table/quotation-table';
import { ReceiptTable } from '../receipt/receipt-table/receipt-table';
import { OwnedDocument, groupByOwner } from './document-owners';
import { Icon, IconName } from '../../shared/icon/icon';

type Tab = 'invoices' | 'receipts' | 'quotations';

/** แท่งหนึ่งเดือนในกราฟเล็กของการ์ดสรุป */
interface MonthBar {
  key: string;      // yyyy-MM
  short: string;    // ธ.ค.
  long: string;     // ธันวาคม 2569
  total: number;
  count: number;
  height: number;   // % ของแท่งสูงสุดในการ์ดนั้น
  current: boolean;
}

interface StatCard {
  tab: Tab;
  label: string;
  caption: string;
  icon: IconName;
  count: number;
  total: number;
  bars: MonthBar[];
}

const TREND_MONTHS = 6;

/**
 * ยอดรวมรายเดือนย้อนหลัง 6 เดือน (รวมเดือนนี้) ตามวันที่ออกเอกสาร
 * ไม่คิด % เทียบเดือนก่อน — เดือนนี้ยังไม่จบ เทียบกับเดือนก่อนเต็มเดือนจะดูเหมือนยอดตกทุกกลางเดือน
 */
function monthlyBars<T>(list: T[], dateOf: (x: T) => string | null | undefined, amountOf: (x: T) => number, now = new Date()): MonthBar[] {
  const sums = new Map<string, { total: number; count: number }>();
  for (const x of list) {
    const k = (dateOf(x) ?? '').slice(0, 7);
    const s = sums.get(k) ?? { total: 0, count: 0 };
    s.total += amountOf(x);
    s.count += 1;
    sums.set(k, s);
  }
  const months = Array.from({ length: TREND_MONTHS }, (_, i) => new Date(now.getFullYear(), now.getMonth() - (TREND_MONTHS - 1 - i), 1));
  const rows = months.map((d) => {
    const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
    return { d, key, ...(sums.get(key) ?? { total: 0, count: 0 }) };
  });
  const max = Math.max(0, ...rows.map((r) => r.total));
  return rows.map((r, i) => ({
    key: r.key,
    short: r.d.toLocaleDateString('th-TH', { month: 'short' }),
    long: r.d.toLocaleDateString('th-TH', { month: 'long', year: 'numeric' }),
    total: r.total,
    count: r.count,
    // มียอดแต่น้อยมากก็ยังเห็นแท่งเตี้ย ๆ (ไม่จมหายไปกับราง)
    height: max > 0 && r.total > 0 ? Math.max(8, (r.total / max) * 100) : 0,
    current: i === rows.length - 1,
  }));
}

/** ผู้ออกของเอกสาร — ใบเสนอราคานับผู้เสนอราคาเป็นผู้ออก */
const issuerOf = (x: InvoiceResponse | ReceiptResponse): OwnedDocument => ({ taxId: x.issuerTaxId, name: x.issuerName });
const sellerOf = (x: QuotationResponse): OwnedDocument => ({ taxId: x.sellerTaxId, name: x.sellerName });

/**
 * ผู้ออกที่เลือกกรองไว้ ('' = ทั้งหมด) — อยู่นอกคอมโพเนนต์ เปิดเอกสารแล้วกลับมาแดชบอร์ดยังกรองผู้ออกเดิม
 * ไม่ใส่ใน URL เพราะคีย์มีเลขผู้เสียภาษี (บุคคลธรรมดาคือเลขบัตรประชาชน) · รีเฟรชหน้าแล้วกลับเป็นทั้งหมด
 */
const selectedOwner = signal('');

@Component({
  selector: 'app-dashboard',
  imports: [RouterLink, NgTemplateOutlet, Icon, InvoiceTable, QuotationTable, ReceiptTable],
  templateUrl: './dashboard.html',
})
export class Dashboard {
  private invoiceService = inject(InvoiceService);
  private quotationService = inject(QuotationService);
  private receiptService = inject(ReceiptService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  protected readonly invoices = signal<InvoiceResponse[]>([]);
  protected readonly receipts = signal<ReceiptResponse[]>([]);
  protected readonly quotations = signal<QuotationResponse[]>([]);
  protected readonly loadingInvoices = signal(true);
  protected readonly loadingReceipts = signal(true);
  protected readonly loadingQuotations = signal(true);

  /** แท็บที่เลือก ผูกกับ ?tab=receipts / ?tab=quotations — กดย้อนกลับจากหน้าอื่นแล้วยังอยู่แท็บเดิม */
  readonly tab = input<string>();
  protected readonly activeTab = computed<Tab>(() => {
    const t = this.tab();
    return t === 'receipts' || t === 'quotations' ? t : 'invoices';
  });

  /** ผู้ออกทุกรายจากเอกสารทั้ง 3 ประเภท */
  private readonly grouping = computed(() =>
    groupByOwner([
      ...this.invoices().map(issuerOf),
      ...this.receipts().map(issuerOf),
      ...this.quotations().map(sellerOf),
    ])
  );
  protected readonly owners = computed(() => this.grouping().options);

  /** ผู้ออกที่กรองอยู่ — ถ้าไม่มีเอกสารเหลือแล้ว (เช่นลบใบสุดท้าย) กลับเป็นทั้งหมด ไม่ค้างหน้าว่าง */
  protected readonly owner = computed(() => {
    const key = selectedOwner();
    return this.owners().some((o) => o.key === key) ? key : '';
  });
  protected readonly ownerLabel = computed(() => this.owners().find((o) => o.key === this.owner())?.label);

  /**
   * ตัวเลือกในช่องกรอง พร้อมจำนวนเอกสาร "ของแท็บที่เปิดอยู่" — ช่องกรองอยู่ข้างแท็บ
   * จำนวนจึงต้องตรงกับตัวเลขบนแท็บ (แท็บใบเสร็จ: ทั้งหมด 20 ไม่ใช่ 43 ที่นับรวมทุกประเภท)
   */
  protected readonly ownerChoices = computed(() => {
    const { options, keyOf } = this.grouping();
    const tab = this.activeTab();
    const docs =
      tab === 'quotations' ? this.quotations().map(sellerOf)
      : tab === 'receipts' ? this.receipts().map(issuerOf)
      : this.invoices().map(issuerOf);
    const counts = new Map<string, number>();
    for (const d of docs) counts.set(keyOf(d), (counts.get(keyOf(d)) ?? 0) + 1);
    return { total: docs.length, options: options.map((o) => ({ ...o, count: counts.get(o.key) ?? 0 })) };
  });

  /** รายการที่แสดงในการ์ดสรุป แท็บ และตาราง — กรองตามผู้ออกแล้ว */
  protected readonly shownInvoices = computed(() => this.ofOwner(this.invoices(), issuerOf));
  protected readonly shownReceipts = computed(() => this.ofOwner(this.receipts(), issuerOf));
  protected readonly shownQuotations = computed(() => this.ofOwner(this.quotations(), sellerOf));

  protected readonly totalNet = computed(() =>
    this.shownInvoices().reduce((s, i) => s + (i.netTotal ?? 0), 0)
  );
  protected readonly totalReceived = computed(() =>
    this.shownReceipts().reduce((s, r) => s + (r.netTotal ?? 0), 0)
  );
  protected readonly totalQuoted = computed(() =>
    this.shownQuotations().reduce((s, q) => s + (q.grandTotal ?? 0), 0)
  );

  /** การ์ดสรุป 3 ใบ (ประเภทละใบ): ยอดรวม + จำนวน + กราฟแท่ง 6 เดือนล่าสุด — กรองตามผู้ออกแล้ว */
  protected readonly stats = computed<StatCard[]>(() => [
    {
      tab: 'invoices', label: 'ใบแจ้งหนี้', caption: 'ยอดชำระสุทธิรวม', icon: 'invoice',
      count: this.shownInvoices().length, total: this.totalNet(),
      bars: monthlyBars(this.shownInvoices(), (x) => x.issueDate, (x) => x.netTotal ?? 0),
    },
    {
      tab: 'receipts', label: 'ใบเสร็จรับเงิน', caption: 'ยอดรับเงินสุทธิรวม', icon: 'receipt',
      count: this.shownReceipts().length, total: this.totalReceived(),
      bars: monthlyBars(this.shownReceipts(), (x) => x.issueDate, (x) => x.netTotal ?? 0),
    },
    {
      tab: 'quotations', label: 'ใบเสนอราคา', caption: 'มูลค่าที่เสนอราคารวม', icon: 'quotation',
      count: this.shownQuotations().length, total: this.totalQuoted(),
      bars: monthlyBars(this.shownQuotations(), (x) => x.issueDate, (x) => x.grandTotal ?? 0),
    },
  ]);

  constructor() {
    this.invoiceService.list().subscribe({
      next: (list) => {
        this.invoices.set(list);
        this.loadingInvoices.set(false);
      },
      error: () => this.loadingInvoices.set(false),
    });
    this.receiptService.list().subscribe({
      next: (list) => {
        this.receipts.set(list);
        this.loadingReceipts.set(false);
      },
      error: () => this.loadingReceipts.set(false),
    });
    this.quotationService.list().subscribe({
      next: (list) => {
        this.quotations.set(list);
        this.loadingQuotations.set(false);
      },
      error: () => this.loadingQuotations.set(false),
    });
  }

  protected selectTab(tab: Tab): void {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { tab: tab === 'invoices' ? null : tab },
      replaceUrl: true,
    });
  }

  protected selectOwner(key: string): void {
    selectedOwner.set(key);
  }

  /** ข้อความตอนกรองแล้วไม่มีเอกสารประเภทนั้น — ไม่กรองใช้ข้อความเดิมของตาราง */
  protected emptyText(docType: string): string | undefined {
    return this.owner() ? `ผู้ออกรายนี้ยังไม่มี${docType}` : undefined;
  }

  private ofOwner<T>(list: T[], owner: (x: T) => OwnedDocument): T[] {
    const key = this.owner();
    if (!key) return list;
    const { keyOf } = this.grouping();
    return list.filter((x) => keyOf(owner(x)) === key);
  }

  protected onInvoiceDeleted(id: number): void {
    this.invoices.update((list) => list.filter((x) => x.id !== id));
  }

  protected onReceiptDeleted(id: number): void {
    this.receipts.update((list) => list.filter((x) => x.id !== id));
  }

  protected onQuotationDeleted(id: number): void {
    this.quotations.update((list) => list.filter((x) => x.id !== id));
  }

  protected money(v: number | null | undefined): string {
    return (v ?? 0).toLocaleString('th-TH', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }
}
