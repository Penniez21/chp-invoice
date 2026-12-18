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
import { Quoter, QuoterService } from '../quoter.service';
import { Pagination } from '../../../shared/pagination/pagination';
import { createPaginator } from '../../../shared/pagination/paginator';
import { LogoPicker } from '../../../shared/logo-picker/logo-picker';
import { DEFAULT_NUMBERING, NUMBER_PREFIX_PATTERN, numberPreview } from '../../../shared/document/auto-number';

@Component({
  selector: 'app-quoter-settings',
  imports: [ReactiveFormsModule, Spinner, AddressPicker, DigitsOnly, Pagination, LogoPicker, Icon],
  templateUrl: './quoter-settings.html',
})
export class QuoterSettings {
  private fb = inject(FormBuilder);
  private service = inject(QuoterService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);

  protected readonly quoters = signal<Quoter[]>([]);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly editingId = signal<number | null>(null);
  protected readonly formOpen = signal(false);
  protected readonly search = signal('');

  protected readonly filtered = computed(() => {
    const q = this.search().trim().toLowerCase();
    if (!q) return this.quoters();
    return this.quoters().filter(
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
    address: [''],
    phone: ['', [thaiPhone]],
    email: ['', [Validators.email]],
    logo: [null as string | null],
    contactName: [''],
    contactPhone: ['', [thaiPhone]],
    contactEmail: ['', [Validators.email]],
    quotationPrefix: [DEFAULT_NUMBERING.quotationPrefix, [Validators.pattern(NUMBER_PREFIX_PATTERN)]],
    quotationStart: [DEFAULT_NUMBERING.quotationStart, [Validators.required, Validators.min(1), Validators.max(999999)]],
  });

  protected readonly numberPreview = numberPreview;

  constructor() {
    queueMicrotask(() => this.load());
  }

  private load(): void {
    this.loading.set(true);
    this.service.list().subscribe({
      next: (list) => {
        this.quoters.set(list);
        this.loading.set(false);
      },
      error: (e) => {
        this.loading.set(false);
        this.toast.error('โหลดรายชื่อผู้เสนอราคาไม่สำเร็จ', apiErrorMessage(e, 'ลองใหม่อีกครั้ง'));
      },
    });
  }

  protected openCreate(): void {
    this.editingId.set(null);
    this.form.reset({
      name: '', taxId: '', address: '', phone: '', email: '', logo: null,
      contactName: '', contactPhone: '', contactEmail: '',
      quotationPrefix: DEFAULT_NUMBERING.quotationPrefix, quotationStart: DEFAULT_NUMBERING.quotationStart,
    });
    this.formOpen.set(true);
  }

  protected openEdit(r: Quoter): void {
    this.editingId.set(r.id);
    this.form.reset({
      name: r.name,
      taxId: r.taxId ?? '',
      address: r.address ?? '',
      phone: r.phone ?? '',
      email: r.email ?? '',
      logo: r.logo,
      contactName: r.contactName ?? '',
      contactPhone: r.contactPhone ?? '',
      contactEmail: r.contactEmail ?? '',
      quotationPrefix: r.quotationPrefix ?? DEFAULT_NUMBERING.quotationPrefix,
      quotationStart: r.quotationStart ?? DEFAULT_NUMBERING.quotationStart,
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
      this.toast.error('ข้อมูลยังไม่ถูกต้อง', 'ตรวจชื่อบริษัท / บุคคล เลขผู้เสียภาษี อีเมล เบอร์โทร ความยาวที่อยู่ และเลขที่ใบเสนอราคาอีกครั้ง');
      return;
    }
    const raw = this.form.getRawValue();
    const payload = {
      name: raw.name,
      taxId: raw.taxId || null,
      address: raw.address || null,
      phone: raw.phone || null,
      email: raw.email || null,
      logo: raw.logo,
      contactName: raw.contactName.trim() || null,
      contactPhone: raw.contactPhone || null,
      contactEmail: raw.contactEmail || null,
      quotationPrefix: raw.quotationPrefix.trim(),
      quotationStart: Math.floor(Number(raw.quotationStart)),
    };

    this.saving.set(true);
    const id = this.editingId();
    const req = id ? this.service.update(id, payload) : this.service.create(payload);
    req.subscribe({
      next: (saved) => {
        this.saving.set(false);
        this.toast.success(id ? 'แก้ไขผู้เสนอราคาแล้ว' : 'เพิ่มผู้เสนอราคาแล้ว', raw.name);
        if (saved.logoAppliedToQuotations) {
          this.toast.info('ใส่โลโก้ให้ใบเสนอราคาเดิมแล้ว', `${saved.logoAppliedToQuotations} ใบที่ยังไม่มีโลโก้`);
        }
        this.closeForm();
        this.load();
      },
      error: (e) => {
        this.saving.set(false);
        this.toast.error('บันทึกไม่สำเร็จ', apiErrorMessage(e, 'ลองใหม่อีกครั้ง'));
      },
    });
  }

  protected async remove(r: Quoter): Promise<void> {
    const ok = await this.confirm.ask({
      title: 'ลบผู้เสนอราคารายนี้?',
      message: 'ใบเสนอราคาที่ออกไปแล้วไม่ได้รับผลกระทบ เพราะเก็บข้อมูลไว้ในตัวเอกสารเอง',
      detail: r.name,
      confirmText: 'ลบผู้เสนอราคา',
      danger: true,
    });
    if (!ok) return;
    this.service.delete(r.id).subscribe({
      next: () => {
        this.toast.success('ลบผู้เสนอราคาแล้ว', r.name);
        this.load();
      },
      error: (e) => this.toast.error('ลบไม่สำเร็จ', apiErrorMessage(e, 'ลองใหม่อีกครั้ง')),
    });
  }
}
