import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { Icon } from '../../../shared/icon/icon';
import { FormArray, FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { InvoiceRequest, InvoiceResponse, InvoiceService } from '../invoice.service';
import { InvoiceDraftService } from '../invoice-draft.service';
import { Stepper, Step } from '../../../shared/stepper/stepper';
import { Spinner } from '../../../shared/spinner/spinner';
import { AddressPicker } from '../../../shared/address/address-picker';
import { DatePicker } from '../../../shared/date-picker/date-picker';
import { DigitsOnly } from '../../../shared/digits-only';
import { thaiPhone, thaiTaxId } from '../../../shared/validators';
import { ToastService } from '../../../shared/toast/toast.service';
import { apiErrorMessage } from '../../../core/api-error';
import { Recipient, RecipientService } from '../../settings/recipient.service';
import { Issuer, IssuerService } from '../../settings/issuer.service';
import { Combobox, ComboOption } from '../../../shared/combobox/combobox';
import { baht, lineSatang } from '../../../shared/money';
import { VAT_MODES, VAT_RATE, VatMode, documentTotals } from '../../../shared/document/vat';
import { PAYMENT_METHODS, PaymentMethod, paymentHint } from '../../../shared/document/payment';
import { TransferAccounts } from '../../../shared/document/transfer-accounts';
import { autoNumberByOwner } from '../../../shared/document/auto-number';

@Component({
  selector: 'app-invoice-form',
  imports: [ReactiveFormsModule, RouterLink, Stepper, Spinner, AddressPicker, DatePicker, DigitsOnly, Combobox, TransferAccounts, Icon],
  templateUrl: './invoice-form.html',
})
export class InvoiceForm implements OnInit {
  private fb = inject(FormBuilder);
  private invoiceService = inject(InvoiceService);
  private draftService = inject(InvoiceDraftService);
  private router = inject(Router);
  private recipientService = inject(RecipientService);
  private issuerService = inject(IssuerService);
  private toast = inject(ToastService);

  /** ผู้รับที่บันทึกไว้ใน "ตั้งค่า → ผู้รับ" สำหรับเลือกเติมอัตโนมัติ */
  protected readonly savedRecipients = signal<Recipient[]>([]);

  /** ผู้รับที่เลือกจาก dropdown — เก็บไว้เพื่อให้ช่องยังโชว์ชื่อที่เลือกหลังเติมข้อมูลแล้ว */
  protected readonly pickedRecipientId = signal('');

  /** ค้นหาได้ทั้งชื่อ เลขภาษี และเบอร์โทร (hint ถูกใช้ในการค้นด้วย) */
  protected readonly recipientOptions = computed<ComboOption[]>(() =>
    this.savedRecipients().map((r) => ({
      value: String(r.id),
      label: r.name,
      hint: [r.taxId, r.phone].filter(Boolean).join(' · '),
    }))
  );

  /** ผู้ออกที่บันทึกไว้ใน "ตั้งค่า → ผู้ออก" สำหรับเลือกเติมอัตโนมัติ */
  protected readonly savedIssuers = signal<Issuer[]>([]);
  protected readonly pickedIssuerId = signal('');
  protected readonly issuerOptions = computed<ComboOption[]>(() =>
    this.savedIssuers().map((i) => ({
      value: String(i.id),
      label: i.name,
      hint: [i.taxId, i.phone].filter(Boolean).join(' · '),
    }))
  );

  // route param (มีเมื่อเป็นโหมดแก้ไข /invoices/:id/edit)
  readonly id = input<string>();

  protected readonly steps: Step[] = [
    { label: 'กรอกข้อมูล', icon: 'edit' },
    { label: 'ตรวจสอบ & รายงาน', icon: 'doc' },
  ];

  protected readonly saving = signal(false);
  protected readonly loadingInvoice = signal(false);
  protected readonly errorMsg = signal<string | null>(null);
  protected readonly editingId = signal<number | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    invoiceNo: ['', Validators.required],
    poNo: [''],
    project: [''],
    issueDate: [this.today(), Validators.required],
    dueDate: [this.today()],
    issuerName: ['', Validators.required],
    issuerTaxId: ['', [thaiTaxId]],
    issuerAddress: [''],
    issuerEmail: ['', [Validators.email]],
    issuerPhone: ['', [thaiPhone]],
    recipientName: ['', Validators.required],
    recipientTaxId: ['', [thaiTaxId]],
    recipientAddress: [''],
    recipientPhone: ['', [thaiPhone]],
    whtRate: [3, [Validators.required, Validators.min(0), Validators.max(100)]],
    vatMode: ['INCLUDED' as VatMode],
    vatRate: [VAT_RATE, [Validators.required, Validators.min(0), Validators.max(100)]],
    paymentMethod: ['' as PaymentMethod | ''],
    chequeBank: [''],
    chequeBranch: [''],
    chequeNo: [''],
    chequeDate: [''],
    items: this.fb.array([this.newItem()]),
  });

  protected readonly vatModes = VAT_MODES;
  protected readonly paymentMethods = PAYMENT_METHODS;
  protected readonly paymentHint = paymentHint;

  private readonly value = toSignal(this.form.valueChanges, {
    initialValue: this.form.getRawValue(),
  });

  // คิดยอดเป็นจำนวนเต็มสตางค์ตามกฎเดียวกับ backend (DocumentTotals) เพื่อให้ตรงกับที่บันทึก/พิมพ์เสมอ:
  // แต่ละบรรทัดปัด 2 ตำแหน่ง HALF_UP → รวม → VAT ตามแบบที่เลือก → ภาษีหักจากราคาก่อน VAT → ชำระ = ทั้งหมด − ภาษีหัก
  private readonly subTotalSatang = computed(() =>
    (this.value().items ?? []).reduce((s, it) => s + lineSatang(it?.quantity, it?.unitPrice), 0n)
  );
  private readonly totals = computed(() =>
    documentTotals(this.subTotalSatang(), this.value().vatMode, this.value().vatRate, this.value().whtRate)
  );

  protected readonly vatMode = computed(() => this.value().vatMode ?? 'INCLUDED');
  protected readonly paymentMethod = computed(() => this.value().paymentMethod ?? '');
  protected readonly subTotal = computed(() => baht(this.subTotalSatang()));
  protected readonly beforeVat = computed(() => baht(this.totals().beforeVat));
  protected readonly vatAmount = computed(() => baht(this.totals().vat));
  protected readonly grandTotal = computed(() => baht(this.totals().grand));
  protected readonly whtAmount = computed(() => baht(this.totals().wht));
  protected readonly netTotal = computed(() => baht(this.totals().net));

  ngOnInit(): void {
    const idVal = this.id();
    if (idVal) {
      this.loadForEdit(+idVal);
    } else {
      const draft = this.draftService.get();
      if (draft) this.restore(draft);
      this.autoFillNumbers(); // เติมเลขรันถัดไปของผู้ออก และเติมใหม่เมื่อเปลี่ยนผู้ออก
    }
    // เก็บ draft เฉพาะโหมดสร้างใหม่ (คงข้อมูลเมื่อกดกลับ) — โหมดแก้ไขโหลดจาก DB จึงไม่แตะ draft
    this.form.valueChanges.subscribe(() => {
      if (this.editingId() === null) this.draftService.save(this.form.getRawValue());
    });

    // รายชื่อผู้รับที่บันทึกไว้ — ล้มเหลวก็ไม่เป็นไร ยังกรอกเองได้ จึงไม่ต้องรบกวนด้วย toast
    this.recipientService.list().subscribe({
      next: (list) => this.savedRecipients.set(list),
      error: () => this.savedRecipients.set([]),
    });

    // รายชื่อผู้ออกที่บันทึกไว้ — เช่นเดียวกัน ล้มเหลวก็ยังกรอกเองได้
    this.issuerService.list().subscribe({
      next: (list) => this.savedIssuers.set(list),
      error: () => this.savedIssuers.set([]),
    });
  }

  /**
   * เติม "เลขที่ใบแจ้งหนี้" และ "หมายเลขสั่งซื้อ" เป็นเลขรันถัดไปของผู้ออกรายนี้ (แต่ละบริษัท/บุคคลรันเลขของตัวเอง)
   * เปลี่ยนผู้ออกแล้วเติมเลขของรายใหม่ให้ (รวมตอนกลับมาจาก draft) — ไม่ทับเลขที่ผู้ใช้พิมพ์เอง และยังแก้เองได้
   */
  private autoFillNumbers(): void {
    const c = this.form.controls;
    autoNumberByOwner({ name: c.issuerName, taxId: c.issuerTaxId }, { invoiceNo: c.invoiceNo, poNo: c.poNo },
      (issuer) => this.invoiceService.nextNumbers(issuer), this.draftService.autoNumbers);
  }

  /** เลือกผู้ออกจาก dropdown → เติมข้อมูลลงฟอร์ม (ยังแก้ทับได้ตามปกติ) */
  protected setVatMode(mode: VatMode): void {
    this.form.controls.vatMode.setValue(mode);
  }

  protected setPaymentMethod(method: PaymentMethod | ''): void {
    this.form.controls.paymentMethod.setValue(method);
  }

  protected applySavedIssuer(idValue: string): void {
    this.pickedIssuerId.set(idValue);
    if (!idValue) return;
    const i = this.savedIssuers().find((x) => String(x.id) === idValue);
    if (!i) return;
    this.form.patchValue({
      issuerName: i.name,
      issuerTaxId: i.taxId ?? '',
      issuerAddress: i.address ?? '',
      issuerEmail: i.email ?? '',
      issuerPhone: i.phone ?? '',
    });
    this.toast.info('เติมข้อมูลผู้ออกแล้ว', i.name);
  }

  /** เลือกผู้รับจาก dropdown → เติมข้อมูลลงฟอร์ม (ยังแก้ทับได้ตามปกติ) */
  protected applySavedRecipient(idValue: string): void {
    this.pickedRecipientId.set(idValue);
    if (!idValue) return; // กดล้างค่า = แค่เลิกอ้างอิงผู้รับที่บันทึกไว้ ไม่ล้างข้อมูลที่กรอกไปแล้ว
    const r = this.savedRecipients().find((x) => String(x.id) === idValue);
    if (!r) return;
    this.form.patchValue({
      recipientName: r.name,
      recipientTaxId: r.taxId ?? '',
      recipientAddress: r.address ?? '',
      recipientPhone: r.phone ?? '',
    });
    this.toast.info('เติมข้อมูลผู้รับแล้ว', r.name);
  }

  get items(): FormArray {
    return this.form.get('items') as FormArray;
  }

  protected lineTotal(index: number): number {
    const it = this.items.at(index).getRawValue();
    return baht(lineSatang(it.quantity, it.unitPrice));
  }

  protected newItem(desc = '', qty = 1, price = 0) {
    return this.fb.nonNullable.group({
      description: [desc, Validators.required],
      quantity: [qty, [Validators.required, Validators.min(0)]],
      unitPrice: [price, [Validators.required, Validators.min(0)]],
    });
  }

  protected addItem(): void {
    this.items.push(this.newItem());
  }

  protected removeItem(index: number): void {
    if (this.items.length > 1) this.items.removeAt(index);
  }

  protected save(): void {
    this.errorMsg.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.errorMsg.set('กรุณากรอกข้อมูลให้ครบและถูกต้อง');
      return;
    }
    this.saving.set(true);
    const raw = this.form.getRawValue();
    const cheque = raw.paymentMethod === 'CHEQUE';
    const payload: InvoiceRequest = {
      ...raw,
      vatRate: this.n(raw.vatRate),
      paymentMethod: raw.paymentMethod || null,
      chequeBank: cheque ? raw.chequeBank.trim() || null : null,
      chequeBranch: cheque ? raw.chequeBranch.trim() || null : null,
      chequeNo: cheque ? raw.chequeNo.trim() || null : null,
      chequeDate: cheque ? raw.chequeDate || null : null,
      poNo: raw.poNo || null,
      project: raw.project.trim() || null,
      dueDate: raw.dueDate || null,
      items: raw.items.map((it) => ({
        description: it.description,
        quantity: this.n(it.quantity),
        unitPrice: this.n(it.unitPrice),
      })),
    };

    const id = this.editingId();
    const req$ = id
      ? this.invoiceService.update(id, payload)
      : this.invoiceService.create(payload);

    req$.subscribe({
      next: (res) => {
        this.saving.set(false);
        this.draftService.clear();
        this.toast.success(id ? 'แก้ไขใบแจ้งหนี้แล้ว' : 'บันทึกใบแจ้งหนี้แล้ว', `เลขที่ ${res.invoiceNo}`);
        this.router.navigate(['/invoices', res.id, 'report']);
      },
      error: (err) => {
        this.saving.set(false);
        const msg = apiErrorMessage(err, 'บันทึกไม่สำเร็จ กรุณาลองใหม่');
        this.errorMsg.set(msg);
        this.toast.error('บันทึกไม่สำเร็จ', msg);
      },
    });
  }

  private loadForEdit(id: number): void {
    this.loadingInvoice.set(true);
    this.editingId.set(id);
    this.draftService.clear();
    this.invoiceService.get(id).subscribe({
      next: (inv) => {
        this.patchFrom(inv);
        this.loadingInvoice.set(false);
      },
      error: () => {
        this.loadingInvoice.set(false);
        this.errorMsg.set('โหลดข้อมูลใบแจ้งหนี้ไม่สำเร็จ');
      },
    });
  }

  private patchFrom(inv: InvoiceResponse): void {
    this.form.patchValue({
      invoiceNo: inv.invoiceNo,
      poNo: inv.poNo ?? '',
      project: inv.project ?? '',
      issueDate: inv.issueDate,
      dueDate: inv.dueDate ?? '',
      issuerName: inv.issuerName,
      issuerTaxId: inv.issuerTaxId ?? '',
      issuerAddress: inv.issuerAddress ?? '',
      issuerEmail: inv.issuerEmail ?? '',
      issuerPhone: inv.issuerPhone ?? '',
      recipientName: inv.recipientName,
      recipientTaxId: inv.recipientTaxId ?? '',
      recipientAddress: inv.recipientAddress ?? '',
      recipientPhone: inv.recipientPhone ?? '',
      whtRate: inv.whtRate,
      vatMode: inv.vatMode ?? 'INCLUDED',
      vatRate: inv.vatRate ?? VAT_RATE,
      paymentMethod: inv.paymentMethod ?? '',
      chequeBank: inv.chequeBank ?? '',
      chequeBranch: inv.chequeBranch ?? '',
      chequeNo: inv.chequeNo ?? '',
      chequeDate: inv.chequeDate ?? '',
    });
    this.setItems(inv.items.map((it) => this.newItem(it.description, it.quantity, it.unitPrice)));
  }

  private restore(draft: Record<string, unknown>): void {
    const items = (draft['items'] as any[]) ?? [];
    if (items.length) {
      this.setItems(items.map((it) => this.newItem(it.description, it.quantity, it.unitPrice)));
    }
    this.form.patchValue(draft as any);
  }

  private setItems(groups: ReturnType<InvoiceForm['newItem']>[]): void {
    const arr = this.items;
    arr.clear();
    groups.forEach((g) => arr.push(g));
    if (arr.length === 0) arr.push(this.newItem());
  }

  protected formatMoney(v: number): string {
    return v.toLocaleString('th-TH', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }

  private n(v: unknown): number {
    const num = Number(v);
    return isFinite(num) ? num : 0;
  }

  private today(): string {
    return new Date().toISOString().slice(0, 10);
  }
}
