import { Component, computed, inject, signal } from '@angular/core';
import { Icon } from '../../../shared/icon/icon';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Spinner } from '../../../shared/spinner/spinner';
import { AddressPicker } from '../../../shared/address/address-picker';
import { DigitsOnly } from '../../../shared/digits-only';
import { thaiPhone, thaiTaxId } from '../../../shared/validators';
import { ToastService } from '../../../shared/toast/toast.service';
import { ConfirmService } from '../../../shared/confirm/confirm.service';
import { apiErrorMessage } from '../../../core/api-error';
import { Issuer, IssuerService } from '../issuer.service';
import { Pagination } from '../../../shared/pagination/pagination';
import { createPaginator } from '../../../shared/pagination/paginator';
import { BranchInput } from '../../../shared/branch-input/branch-input';
import { branchLabel } from '../../../shared/document/branch';
import { DEFAULT_NUMBERING, NUMBER_PREFIX_PATTERN, numberPreview } from '../../../shared/document/auto-number';

@Component({
  selector: 'app-issuer-settings',
  imports: [ReactiveFormsModule, Spinner, AddressPicker, DigitsOnly, Pagination, BranchInput, Icon],
  templateUrl: './issuer-settings.html',
})
export class IssuerSettings {
  private fb = inject(FormBuilder);
  private service = inject(IssuerService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);

  protected readonly issuers = signal<Issuer[]>([]);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly editingId = signal<number | null>(null);
  protected readonly formOpen = signal(false);
  protected readonly search = signal('');

  protected readonly filtered = computed(() => {
    const q = this.search().trim().toLowerCase();
    if (!q) return this.issuers();
    return this.issuers().filter(
      (r) =>
        r.name.toLowerCase().includes(q) ||
        (r.taxId ?? '').includes(q) ||
        (r.phone ?? '').includes(q) ||
        (r.email ?? '').toLowerCase().includes(q) ||
        (r.address ?? '').toLowerCase().includes(q)
    );
  });

  protected readonly pager = createPaginator(this.filtered);

  /** เปลี่ยนคำค้น → กลับไปหน้า 1 ไม่งั้นอาจค้างอยู่หน้าที่ไม่มีข้อมูลแล้ว */
  protected onSearch(v: string): void {
    this.search.set(v);
    this.pager.reset();
  }

  protected readonly form = this.fb.nonNullable.group({
    name: ['', Validators.required],
    taxId: ['', [thaiTaxId]],
    branch: [null as string | null],
    address: [''],
    email: ['', [Validators.email]],
    phone: ['', [thaiPhone]],
    invoicePrefix: [DEFAULT_NUMBERING.invoicePrefix, [Validators.pattern(NUMBER_PREFIX_PATTERN)]],
    invoiceStart: [DEFAULT_NUMBERING.invoiceStart, [Validators.required, Validators.min(1), Validators.max(999999)]],
    receiptPrefix: [DEFAULT_NUMBERING.receiptPrefix, [Validators.pattern(NUMBER_PREFIX_PATTERN)]],
    receiptStart: [DEFAULT_NUMBERING.receiptStart, [Validators.required, Validators.min(1), Validators.max(999999)]],
  });

  protected readonly numberPreview = numberPreview;

  protected readonly branchLabel = branchLabel;

  constructor() {
    queueMicrotask(() => this.load());
  }

  private load(): void {
    this.loading.set(true);
    this.service.list().subscribe({
      next: (list) => {
        this.issuers.set(list);
        this.loading.set(false);
      },
      error: (e) => {
        this.loading.set(false);
        this.toast.error('โหลดรายชื่อผู้ออกไม่สำเร็จ', apiErrorMessage(e, 'ลองใหม่อีกครั้ง'));
      },
    });
  }

  protected openCreate(): void {
    this.editingId.set(null);
    this.form.reset({
      name: '', taxId: '', branch: null, address: '', email: '', phone: '',
      invoicePrefix: DEFAULT_NUMBERING.invoicePrefix, invoiceStart: DEFAULT_NUMBERING.invoiceStart,
      receiptPrefix: DEFAULT_NUMBERING.receiptPrefix, receiptStart: DEFAULT_NUMBERING.receiptStart,
    });
    this.formOpen.set(true);
  }

  protected openEdit(r: Issuer): void {
    this.editingId.set(r.id);
    this.form.reset({
      name: r.name,
      taxId: r.taxId ?? '',
      branch: r.branch ?? null,
      address: r.address ?? '',
      email: r.email ?? '',
      phone: r.phone ?? '',
      invoicePrefix: r.invoicePrefix ?? DEFAULT_NUMBERING.invoicePrefix,
      invoiceStart: r.invoiceStart ?? DEFAULT_NUMBERING.invoiceStart,
      receiptPrefix: r.receiptPrefix ?? DEFAULT_NUMBERING.receiptPrefix,
      receiptStart: r.receiptStart ?? DEFAULT_NUMBERING.receiptStart,
    });
    this.formOpen.set(true);
  }

  protected closeForm(): void {
    this.formOpen.set(false);
    this.editingId.set(null);
  }

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.toast.error('ข้อมูลยังไม่ถูกต้อง', 'ตรวจชื่อผู้ออก เลขผู้เสียภาษี อีเมล เบอร์โทร ความยาวที่อยู่ และเลขที่เอกสารอีกครั้ง');
      return;
    }
    const raw = this.form.getRawValue();
    const payload = {
      name: raw.name,
      taxId: raw.taxId || null,
      branch: raw.branch || null,
      address: raw.address || null,
      email: raw.email || null,
      phone: raw.phone || null,
      invoicePrefix: raw.invoicePrefix.trim(),
      invoiceStart: Math.floor(Number(raw.invoiceStart)),
      receiptPrefix: raw.receiptPrefix.trim(),
      receiptStart: Math.floor(Number(raw.receiptStart)),
    };

    this.saving.set(true);
    const id = this.editingId();
    const req = id ? this.service.update(id, payload) : this.service.create(payload);
    req.subscribe({
      next: () => {
        this.saving.set(false);
        this.toast.success(id ? 'แก้ไขผู้ออกแล้ว' : 'เพิ่มผู้ออกแล้ว', raw.name);
        this.closeForm();
        this.load();
      },
      error: (e) => {
        this.saving.set(false);
        this.toast.error('บันทึกไม่สำเร็จ', apiErrorMessage(e, 'ลองใหม่อีกครั้ง'));
      },
    });
  }

  protected async remove(r: Issuer): Promise<void> {
    const ok = await this.confirm.ask({
      title: 'ลบผู้ออกรายนี้?',
      message: 'ใบแจ้งหนี้ที่ออกไปแล้วไม่ได้รับผลกระทบ เพราะเก็บข้อมูลผู้ออกไว้ในตัวเอกสารเอง',
      detail: r.name,
      confirmText: 'ลบผู้ออก',
      danger: true,
    });
    if (!ok) return;
    this.service.delete(r.id).subscribe({
      next: () => {
        this.toast.success('ลบผู้ออกแล้ว', r.name);
        this.load();
      },
      error: (e) => this.toast.error('ลบไม่สำเร็จ', apiErrorMessage(e, 'ลองใหม่อีกครั้ง')),
    });
  }
}
