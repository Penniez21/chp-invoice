import { Component, ElementRef, OnInit, computed, inject, input, signal, viewChild } from '@angular/core';
import { Icon } from '../../../shared/icon/icon';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { ExpenseCategory, ExpenseRequest, ExpenseService } from '../expense.service';
import { Spinner } from '../../../shared/spinner/spinner';
import { DatePicker } from '../../../shared/date-picker/date-picker';
import { Combobox, ComboOption } from '../../../shared/combobox/combobox';
import { ToastService } from '../../../shared/toast/toast.service';
import { ConfirmService } from '../../../shared/confirm/confirm.service';
import { apiErrorMessage } from '../../../core/api-error';
import { EXPENSE_CATEGORIES, EXPENSE_VAT_MODES, money, todayIso, vatModeOf } from '../expense-options';
import { VAT_RATE, VatMode, documentTotals } from '../../../shared/document/vat';
import { baht, decimal, toSatang } from '../../../shared/money';

/** โครงการที่ใช้ล่าสุด (สูงสุด 4) — ความสะดวกเฉพาะเครื่องนี้ เก็บใน localStorage ได้ไม่ได้ก็ไม่เป็นไร */
const RECENT_KEY = 'chp_recent_expense_projects';
function readRecent(): string[] {
  try {
    const v = JSON.parse(localStorage.getItem(RECENT_KEY) ?? '[]');
    return Array.isArray(v) ? v.filter((x) => typeof x === 'string').slice(0, 4) : [];
  } catch {
    return [];
  }
}
function rememberProject(p: string): void {
  try {
    localStorage.setItem(RECENT_KEY, JSON.stringify([p, ...readRecent().filter((x) => x !== p)].slice(0, 4)));
  } catch {
    // โหมดส่วนตัว / ปิด storage — ข้ามไป
  }
}

/**
 * หน้าบันทึก/แก้ไขรายจ่าย — ออกแบบให้กรอกบนมือถือเร็ว:
 * โครงการล่าสุดเป็นปุ่มแตะ · หมวดเป็นไอคอนแตะ · ช่องเงินตัวใหญ่ใช้แป้นตัวเลข
 * "บันทึกแล้วเพิ่มต่อ" คงวันที่/โครงการ/หมวดไว้ กรอกหลายรายการติดกันได้เลย
 */
@Component({
  selector: 'app-expense-form',
  imports: [ReactiveFormsModule, Spinner, DatePicker, Combobox, Icon],
  templateUrl: './expense-form.html',
})
export class ExpenseForm implements OnInit {
  private fb = inject(FormBuilder);
  private service = inject(ExpenseService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);

  /** route param (โหมดแก้ไข /expenses/:id/edit) */
  readonly id = input<string>();

  private readonly descriptionInput = viewChild<ElementRef<HTMLInputElement>>('descriptionInput');

  protected readonly categories = EXPENSE_CATEGORIES;
  protected readonly vatModes = EXPENSE_VAT_MODES;
  protected readonly vatRate = VAT_RATE;
  protected readonly projects = signal<string[]>([]);
  protected readonly projectOptions = computed<ComboOption[]>(() => this.projects().map((p) => ({ value: p, label: p })));
  protected readonly recent = signal<string[]>(readRecent());
  protected readonly editingId = signal<number | null>(null);
  protected readonly loadingItem = signal(false);
  protected readonly saving = signal(false);
  protected readonly errorMsg = signal<string | null>(null);
  /** จำนวนรายการที่บันทึกต่อเนื่องในหน้านี้ (ปุ่ม "บันทึกแล้วเพิ่มต่อ") */
  protected readonly savedCount = signal(0);
  protected readonly money = money;

  /** โครงการที่หน้าสรุปกรองไว้ตอนกดเข้ามา — บันทึกเสร็จแล้วกลับไปหน้าสรุปตัวกรองเดิม */
  private readonly filterProject = this.route.snapshot.queryParamMap.get('project') ?? '';

  protected readonly form = this.fb.nonNullable.group({
    expenseDate: [todayIso(), Validators.required],
    project: [this.filterProject || readRecent()[0] || '', [Validators.required, Validators.maxLength(255)]],
    category: ['MATERIAL' as ExpenseCategory],
    description: ['', [Validators.required, Validators.maxLength(255)]],
    amount: [null as number | null, [Validators.required, Validators.min(0.01)]],
    vatMode: ['NONE' as VatMode],
    note: ['', [Validators.maxLength(1000)]],
  });

  private readonly value = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });

  // คิดเป็นจำนวนเต็มสตางค์ด้วยกฎเดียวกับ backend (document/DocumentTotals.java) ยอดบนฟอร์มจึงตรงกับที่บันทึก
  // รวม VAT แล้ว: VAT = ยอด × 7 / 107 · ก่อน VAT = ส่วนต่าง · จ่ายจริง = ยอดที่กรอก
  // ภาษีหัก ณ ที่จ่ายไม่เกี่ยวกับรายจ่าย — ส่งอัตรา 0 แล้วใช้แค่ ก่อน VAT / VAT / ยอดรวม
  private readonly totals = computed(() => {
    const d = decimal(this.value().amount);
    return documentTotals(toSatang(d.units, d.scale), this.value().vatMode, VAT_RATE, 0);
  });
  protected readonly beforeVat = computed(() => baht(this.totals().beforeVat));
  protected readonly vatAmount = computed(() => baht(this.totals().vat));
  protected readonly grandTotal = computed(() => baht(this.totals().grand));
  protected readonly vatHint = computed(() => vatModeOf(this.value().vatMode).hint);

  ngOnInit(): void {
    this.service.projects().subscribe({ next: (l) => this.projects.set(l), error: () => {} });
    const idVal = this.id();
    if (idVal) this.loadForEdit(+idVal);
  }

  protected pickProject(p: string): void {
    this.form.patchValue({ project: p });
  }

  protected pickCategory(c: ExpenseCategory): void {
    this.form.patchValue({ category: c });
  }

  protected pickVatMode(m: VatMode): void {
    this.form.patchValue({ vatMode: m });
  }

  protected save(addAnother = false): void {
    this.errorMsg.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.errorMsg.set('กรุณากรอกข้อมูลให้ครบ');
      return;
    }
    const raw = this.form.getRawValue();
    const payload: ExpenseRequest = {
      expenseDate: raw.expenseDate,
      project: raw.project.trim(),
      category: raw.category,
      description: raw.description.trim(),
      amount: Number(raw.amount),
      vatMode: raw.vatMode,
      note: raw.note.trim() || null,
    };
    this.saving.set(true);
    const id = this.editingId();
    const req$ = id ? this.service.update(id, payload) : this.service.create(payload);
    req$.subscribe({
      next: (res) => {
        this.saving.set(false);
        rememberProject(res.project);
        this.recent.set(readRecent());
        if (addAnother && !id) {
          // กรอกต่อ: เก็บวันที่ โครงการ หมวด ไว้ ล้างเฉพาะรายการ/เงิน/หมายเหตุ แล้วโฟกัสช่องรายการ
          this.savedCount.update((n) => n + 1);
          this.toast.success('บันทึกแล้ว', `${res.description} · ฿ ${money(res.total)}`);
          this.form.patchValue({ description: '', amount: null, note: '' });
          this.form.controls.description.markAsUntouched();
          this.form.controls.amount.markAsUntouched();
          this.descriptionInput()?.nativeElement.focus();
          return;
        }
        this.toast.success(id ? 'แก้ไขรายจ่ายแล้ว' : 'บันทึกรายจ่ายแล้ว', `${res.description} · ฿ ${money(res.total)}`);
        this.backToSummary(res.expenseDate);
      },
      error: (err) => {
        this.saving.set(false);
        const msg = apiErrorMessage(err, 'บันทึกไม่สำเร็จ กรุณาลองใหม่');
        this.errorMsg.set(msg);
        this.toast.error('บันทึกไม่สำเร็จ', msg);
      },
    });
  }

  protected async remove(): Promise<void> {
    const id = this.editingId();
    if (!id) return;
    const raw = this.form.getRawValue();
    const ok = await this.confirm.ask({
      title: 'ลบรายจ่ายนี้?',
      message: 'ลบแล้วกู้คืนไม่ได้',
      detail: `${raw.description} · ฿ ${money(Number(raw.amount))}`,
      confirmText: 'ลบรายจ่าย',
      danger: true,
    });
    if (!ok) return;
    this.saving.set(true);
    this.service.delete(id).subscribe({
      next: () => {
        this.saving.set(false);
        this.toast.success('ลบรายจ่ายแล้ว', raw.description);
        this.backToSummary(raw.expenseDate);
      },
      error: (err) => {
        this.saving.set(false);
        this.toast.error('ลบไม่สำเร็จ', apiErrorMessage(err, 'ลองใหม่อีกครั้ง'));
      },
    });
  }

  /** กลับหน้าสรุปรายวันของเดือนที่รายการนี้อยู่ (ตัวกรองโครงการเดิมตอนกดเข้ามา) */
  protected backToSummary(isoDate?: string): void {
    const [y, m] = (isoDate ?? this.form.controls.expenseDate.value ?? todayIso()).split('-').map(Number);
    const queryParams: Record<string, string | number> = { mode: 'DAY', year: y, month: m };
    if (this.filterProject) queryParams['project'] = this.filterProject;
    this.router.navigate(['/expenses'], { queryParams });
  }

  private loadForEdit(id: number): void {
    this.loadingItem.set(true);
    this.editingId.set(id);
    this.service.get(id).subscribe({
      next: (e) => {
        this.form.patchValue({
          expenseDate: e.expenseDate,
          project: e.project,
          category: e.category,
          description: e.description,
          amount: e.amount,
          vatMode: e.vatMode ?? 'NONE',
          note: e.note ?? '',
        });
        this.loadingItem.set(false);
      },
      error: () => {
        this.loadingItem.set(false);
        this.errorMsg.set('โหลดรายจ่ายไม่สำเร็จ');
      },
    });
  }
}
