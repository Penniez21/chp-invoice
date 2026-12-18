import { Component, computed, inject, signal } from '@angular/core';
import { Icon } from '../../../shared/icon/icon';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Expense, ExpenseService, ExpenseSummary, SummaryGroup } from '../expense.service';
import { Spinner } from '../../../shared/spinner/spinner';
import { Combobox, ComboOption } from '../../../shared/combobox/combobox';
import { ToastService } from '../../../shared/toast/toast.service';
import { apiErrorMessage } from '../../../core/api-error';
import { THAI_MONTHS, THAI_MONTHS_SHORT, be, categoryOf, dayLabel, money } from '../expense-options';

interface DayGroup {
  date: string;
  total: number;
  entries: Expense[];
}

/**
 * หน้า "บันทึกรายจ่าย" — สรุปยอดรายวัน / รายเดือน / รายปี แยกโครงการได้ (ออกแบบให้ใช้บนมือถือเป็นหลัก)
 * รายวัน = ทุกวันของเดือนที่เลือก พร้อมรายการของแต่ละวัน · รายเดือน = 12 เดือนของปี · รายปี = ทุกปี
 * แตะปี → ดูรายเดือนของปีนั้น · แตะเดือน → ดูรายวันของเดือนนั้น · ตัวกรองอยู่ใน URL กดย้อนกลับแล้วไม่หาย
 */
@Component({
  selector: 'app-expense-summary',
  imports: [RouterLink, Spinner, Combobox, Icon],
  templateUrl: './expense-summary.html',
})
export class ExpenseSummaryPage {
  private service = inject(ExpenseService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private toast = inject(ToastService);

  protected readonly groups: { value: SummaryGroup; label: string }[] = [
    { value: 'DAY', label: 'รายวัน' },
    { value: 'MONTH', label: 'รายเดือน' },
    { value: 'YEAR', label: 'รายปี' },
  ];

  protected readonly mode = signal<SummaryGroup>('DAY');
  protected readonly year = signal(new Date().getFullYear());
  protected readonly month = signal(new Date().getMonth() + 1);
  protected readonly project = signal('');

  protected readonly summary = signal<ExpenseSummary | null>(null);
  protected readonly entries = signal<Expense[]>([]);
  protected readonly loading = signal(true);

  private readonly projects = signal<string[]>([]);
  protected readonly projectOptions = computed<ComboOption[]>(() =>
    this.projects().map((p) => ({ value: p, label: p })),
  );

  protected readonly categoryOf = categoryOf;
  protected readonly dayLabel = dayLabel;
  protected readonly money = money;
  protected readonly be = be;

  /** ข้อความช่วงที่ดูอยู่ — ใช้ทั้งปุ่มเลื่อนช่วงและหัวการ์ดยอดรวม */
  protected readonly periodLabel = computed(() => {
    switch (this.mode()) {
      case 'DAY':
        return `${THAI_MONTHS[this.month() - 1]} ${be(this.year())}`;
      case 'MONTH':
        return `ปี ${be(this.year())}`;
      default:
        return 'ทุกปี';
    }
  });

  /** รายวัน: จัดกลุ่มรายการตามวันที่ ใหม่สุดก่อน (วันนี้อยู่บนสุด) */
  protected readonly dayGroups = computed<DayGroup[]>(() => {
    // รวมเป็นสตางค์ (จำนวนเต็ม) — บวกทศนิยมแบบ float ตรง ๆ จะได้เศษอย่าง 0.1 + 0.2 = 0.30000000000000004
    const map = new Map<string, DayGroup & { satang: number }>();
    for (const e of this.entries()) {
      const g = map.get(e.expenseDate) ?? { date: e.expenseDate, total: 0, satang: 0, entries: [] };
      g.satang += Math.round(e.total * 100);
      g.total = g.satang / 100;
      g.entries.push(e);
      map.set(e.expenseDate, g);
    }
    return [...map.values()].sort((a, b) => b.date.localeCompare(a.date));
  });

  /** ความยาวแท่งเทียบกับค่ามากสุดในชุด (0–100%) */
  protected barMax = computed(() => {
    const s = this.summary();
    return Math.max(1, ...(s?.buckets ?? []).map((b) => b.total));
  });
  protected readonly dayMax = computed(() => Math.max(1, ...this.dayGroups().map((g) => g.total)));
  protected readonly categoryMax = computed(() => Math.max(1, ...(this.summary()?.byCategory ?? []).map((c) => c.total)));
  protected readonly projectMax = computed(() => Math.max(1, ...(this.summary()?.byProject ?? []).map((p) => p.total)));

  /** เดือน/ปีปัจจุบัน — เน้นแถวนั้นในรายการรายเดือน/รายปี */
  protected readonly nowKey = (() => {
    const d = new Date();
    return { month: `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`, year: String(d.getFullYear()) };
  })();

  constructor() {
    const q = this.route.snapshot.queryParamMap;
    const m = q.get('mode');
    if (m === 'DAY' || m === 'MONTH' || m === 'YEAR') this.mode.set(m);
    const y = Number(q.get('year'));
    if (y >= 1900 && y <= 9999) this.year.set(y);
    const mo = Number(q.get('month'));
    if (mo >= 1 && mo <= 12) this.month.set(mo);
    this.project.set(q.get('project') ?? '');

    this.service.projects().subscribe({ next: (l) => this.projects.set(l), error: () => {} });
    this.load();
  }

  protected setMode(m: SummaryGroup): void {
    if (this.mode() === m) return;
    this.mode.set(m);
    this.reload();
  }

  protected setProject(p: string): void {
    this.project.set(p ?? '');
    this.reload();
  }

  /** ◀ ▶ เลื่อนทีละเดือน (รายวัน) หรือทีละปี (รายเดือน) */
  protected shift(delta: number): void {
    if (this.mode() === 'DAY') {
      let m = this.month() + delta;
      let y = this.year();
      if (m < 1) { m = 12; y--; }
      if (m > 12) { m = 1; y++; }
      this.month.set(m);
      this.year.set(y);
    } else if (this.mode() === 'MONTH') {
      this.year.update((y) => y + delta);
    }
    this.reload();
  }

  /** แตะแถวรายปี → รายเดือนของปีนั้น · แตะแถวรายเดือน → รายวันของเดือนนั้น */
  protected drill(key: string): void {
    const [y, m] = key.split('-').map(Number);
    this.year.set(y);
    if (this.mode() === 'YEAR') {
      this.mode.set('MONTH');
    } else if (this.mode() === 'MONTH') {
      this.month.set(m);
      this.mode.set('DAY');
    }
    this.reload();
  }

  protected bucketLabel(key: string): string {
    if (this.mode() === 'MONTH') return THAI_MONTHS[Number(key.split('-')[1]) - 1];
    if (this.mode() === 'YEAR') return `พ.ศ. ${be(Number(key))}`;
    return dayLabel(key);
  }

  protected bucketShortLabel(key: string): string {
    return this.mode() === 'MONTH' ? THAI_MONTHS_SHORT[Number(key.split('-')[1]) - 1] : this.bucketLabel(key);
  }

  /** ความกว้างแท่ง (%) — ยอดเล็กมากยังเห็นแท่งขั้นต่ำ 2% (ใช้กับแท่งเท่านั้น ไม่ใช่ตัวเลขสัดส่วน) */
  protected pct(v: number, max: number): number {
    return Math.max(v > 0 ? 2 : 0, Math.round((v / max) * 100));
  }

  /** สัดส่วนต่อยอดรวม สำหรับแสดงเป็นตัวเลข — น้อยกว่า 1% แสดง "<1%" ไม่ปัดขึ้นให้ดูเยอะเกินจริง */
  protected share(v: number, total: number): string {
    if (!total) return '0%';
    const p = (v / total) * 100;
    return p > 0 && p < 1 ? '<1%' : `${Math.round(p)}%`;
  }

  /** ลิงก์ไปหน้าบันทึก — ส่งโครงการที่กรองอยู่ไปเติมให้ และวันที่ในเดือนที่ดูอยู่ (ถ้าไม่ใช่เดือนนี้) */
  protected newQuery(): Record<string, string> {
    const q: Record<string, string> = {};
    if (this.project()) q['project'] = this.project();
    return q;
  }

  private reload(): void {
    const qp: Record<string, string | number | null> = {
      mode: this.mode(),
      year: this.mode() === 'YEAR' ? null : this.year(),
      month: this.mode() === 'DAY' ? this.month() : null,
      project: this.project() || null,
    };
    this.router.navigate([], { relativeTo: this.route, queryParams: qp, replaceUrl: true });
    this.load();
  }

  private load(): void {
    this.loading.set(true);
    const mode = this.mode();
    const project = this.project() || null;
    this.service.summary(mode, { year: this.year(), month: this.month(), project }).subscribe({
      next: (s) => {
        this.summary.set(s);
        if (mode !== 'DAY') this.loading.set(false);
      },
      error: (e) => {
        this.loading.set(false);
        this.toast.error('โหลดสรุปรายจ่ายไม่สำเร็จ', apiErrorMessage(e, 'ลองใหม่อีกครั้ง'));
      },
    });
    if (mode === 'DAY') {
      const y = this.year();
      const m = String(this.month()).padStart(2, '0');
      const last = new Date(y, this.month(), 0).getDate();
      this.service.list({ from: `${y}-${m}-01`, to: `${y}-${m}-${last}`, project }).subscribe({
        next: (l) => {
          this.entries.set(l);
          this.loading.set(false);
        },
        error: () => this.loading.set(false),
      });
    } else {
      this.entries.set([]);
    }
  }
}
