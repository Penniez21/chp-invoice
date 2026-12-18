import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { Icon } from '../../../shared/icon/icon';
import { FormArray, FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { WhtCertificate, WhtCertificateRequest, WhtCondition, WhtFormType, WhtIncomeType, WhtService } from '../wht.service';
import { WhtDraftService } from '../wht-draft.service';
import { Spinner } from '../../../shared/spinner/spinner';
import { AddressPicker } from '../../../shared/address/address-picker';
import { AddressDataService, Province } from '../../../shared/address/address-data.service';
import { DatePicker } from '../../../shared/date-picker/date-picker';
import { DigitsOnly } from '../../../shared/digits-only';
import { thaiTaxId } from '../../../shared/validators';
import { Combobox, ComboOption } from '../../../shared/combobox/combobox';
import { ToastService } from '../../../shared/toast/toast.service';
import { apiErrorMessage } from '../../../core/api-error';
import { Quoter, QuoterService } from '../../settings/quoter.service';
import { Issuer, IssuerService } from '../../settings/issuer.service';
import {
  PAYEE_TITLES, WHT_CONDITIONS, WHT_FORM_TYPES, WHT_INCOME_TYPES, WHT_RATES, certificateRow, payeeFullName, taxFor,
} from '../wht-options';

/**
 * หน้ากรอกหนังสือรับรองการหักภาษี ณ ที่จ่าย — ช่องและลำดับตามหน้ากรอก ภ.ง.ด.3 ของกรมสรรพากร
 * (ภาพหน้าจอจากผู้ใช้): ผู้ถูกหักภาษี (เลขผู้เสียภาษี คำนำหน้า ชื่อ ที่อยู่ทีละช่อง) → รายการเงินได้ทีละครั้งที่จ่าย
 * เพิ่มส่วนผู้มีหน้าที่หักภาษี (ผู้จ่าย) และเลขที่หนังสือ เพราะต้องพิมพ์บนหนังสือรับรอง 50 ทวิ
 */
@Component({
  selector: 'app-wht-form',
  imports: [ReactiveFormsModule, RouterLink, Spinner, AddressPicker, DatePicker, DigitsOnly, Combobox, Icon],
  templateUrl: './wht-form.html',
})
export class WhtForm implements OnInit {
  private fb = inject(FormBuilder);
  private service = inject(WhtService);
  private draftService = inject(WhtDraftService);
  private router = inject(Router);
  private toast = inject(ToastService);
  private quoterService = inject(QuoterService);
  private issuerService = inject(IssuerService);
  private addressData = inject(AddressDataService);

  /** route param (มีเมื่อเป็นโหมดแก้ไข /wht/:id/edit) */
  readonly id = input<string>();

  protected readonly saving = signal(false);
  protected readonly loadingCert = signal(false);
  protected readonly errorMsg = signal<string | null>(null);
  protected readonly editingId = signal<number | null>(null);

  protected readonly incomeTypeOptions: ComboOption[] = WHT_INCOME_TYPES.map((t) => ({ value: t.value, label: t.label }));
  protected readonly rates = WHT_RATES;
  protected readonly conditions = WHT_CONDITIONS;
  protected readonly formTypes = WHT_FORM_TYPES;
  protected readonly titles = PAYEE_TITLES;
  protected readonly certificateRow = certificateRow;

  protected readonly form = this.fb.nonNullable.group({
    bookNo: [''],
    certNo: [''],
    sequenceNo: [''],
    formType: ['PND3' as WhtFormType],
    issueDate: [this.today(), Validators.required],
    payerName: ['', Validators.required],
    payerTaxId: ['', [thaiTaxId]],
    payerAddress: [''],
    payeeTaxId: ['', [Validators.required, thaiTaxId]],
    payeeTitle: ['นาย', Validators.required],
    payeeFirstName: ['', Validators.required],
    payeeMiddleName: [''],
    payeeLastName: [''],
    addrBuilding: [''],
    addrRoom: [''],
    addrFloor: [''],
    addrVillage: [''],
    addrNo: [''],
    addrMoo: [''],
    addrSoi: [''],
    addrYaek: [''],
    addrRoad: [''],
    addrProvince: [''],
    addrDistrict: [''],
    addrSubdistrict: [''],
    addrPostcode: ['', [Validators.pattern(/^\d{5}$/)]],
    items: this.fb.array([this.newItem()]),
  });

  private readonly value = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });

  // ---- ที่อยู่: จังหวัด → เขต/อำเภอ → แขวง/ตำบล → รหัสไปรษณีย์ ----
  private readonly provinces = signal<Province[]>([]);
  protected readonly provinceOptions = computed<ComboOption[]>(() =>
    this.provinces().map((p) => ({ value: p.n, label: p.n })),
  );
  private readonly amphures = computed(
    () => this.provinces().find((p) => p.n === this.value().addrProvince)?.a ?? [],
  );
  protected readonly districtOptions = computed<ComboOption[]>(() =>
    this.amphures().map((a) => ({ value: a.n, label: a.n })),
  );
  private readonly tambons = computed(
    () => this.amphures().find((a) => a.n === this.value().addrDistrict)?.t ?? [],
  );
  protected readonly subdistrictOptions = computed<ComboOption[]>(() =>
    this.tambons().map((t) => ({ value: t.n, label: t.n, hint: t.z })),
  );

  // ---- ผู้มีหน้าที่หักภาษี: เลือกจากผู้เสนอราคา / ผู้ออกที่บันทึกไว้ ----
  private readonly savedQuoters = signal<Quoter[]>([]);
  private readonly savedIssuers = signal<Issuer[]>([]);
  protected readonly pickedPayer = signal('');
  protected readonly payerOptions = computed<ComboOption[]>(() => [
    ...this.savedQuoters().map((q) => ({ value: `q:${q.id}`, label: q.name, hint: q.taxId ?? '' })),
    ...this.savedIssuers().map((i) => ({ value: `i:${i.id}`, label: i.name, hint: i.taxId ?? '' })),
  ]);

  // ---- ผู้ถูกหักภาษี: เลือกจากหนังสือรับรองที่เคยออกให้ (คนเดิมรับเงินซ้ำบ่อย) ----
  private readonly pastCerts = signal<WhtCertificate[]>([]);
  protected readonly pickedPayee = signal('');
  protected readonly payeeOptions = computed<ComboOption[]>(() => {
    const seen = new Set<string>();
    const out: ComboOption[] = [];
    for (const c of this.pastCerts()) {
      if (seen.has(c.payeeTaxId)) continue; // รายการเรียงใหม่สุดก่อน → ได้ข้อมูลล่าสุดของแต่ละคน
      seen.add(c.payeeTaxId);
      out.push({ value: String(c.id), label: payeeFullName(c), hint: c.payeeTaxId });
    }
    return out;
  });

  // ---- ยอดรวม ----
  protected readonly lineTaxes = computed(() =>
    (this.value().items ?? []).map((it) => taxFor(it?.amount, it?.taxRate ?? '', it?.tax)),
  );
  protected readonly totalAmount = computed(() =>
    (this.value().items ?? []).reduce((s, it) => s + (Number(it?.amount) || 0), 0),
  );
  protected readonly totalTax = computed(() => this.lineTaxes().reduce((s, t) => s + t, 0));

  ngOnInit(): void {
    this.addressData.load().subscribe((list) => this.provinces.set(list));

    const idVal = this.id();
    if (idVal) {
      this.loadForEdit(+idVal);
    } else {
      const draft = this.draftService.get();
      if (draft) this.restore(draft);
    }
    this.form.valueChanges.subscribe(() => {
      if (this.editingId() === null) this.draftService.save(this.form.getRawValue());
    });

    this.quoterService.list().subscribe({ next: (l) => this.savedQuoters.set(l), error: () => {} });
    this.issuerService.list().subscribe({ next: (l) => this.savedIssuers.set(l), error: () => {} });
    this.service.list().subscribe({
      next: (list) => {
        this.pastCerts.set(list);
        // ใบใหม่ที่ยังไม่ได้กรอกผู้จ่าย → ใช้ผู้จ่ายของใบล่าสุด (ปกติเป็นบริษัทเดิมทุกใบ)
        const latest = list[0];
        if (latest && this.editingId() === null && !this.form.controls.payerName.value.trim()) {
          this.form.patchValue({
            payerName: latest.payerName,
            payerTaxId: latest.payerTaxId ?? '',
            payerAddress: latest.payerAddress ?? '',
          });
        }
      },
      error: () => {},
    });
  }

  get items(): FormArray {
    return this.form.get('items') as FormArray;
  }

  protected newItem(it?: Partial<{ payDate: string; incomeType: WhtIncomeType; incomeNote: string | null; amount: number; taxRate: string; tax: number | null; condition: WhtCondition }>) {
    return this.fb.nonNullable.group({
      payDate: [it?.payDate ?? this.today(), Validators.required],
      incomeType: [(it?.incomeType ?? '') as WhtIncomeType | '', Validators.required],
      incomeNote: [it?.incomeNote ?? ''],
      amount: [it?.amount ?? (null as number | null), [Validators.required, Validators.min(0.01)]],
      taxRate: [it?.taxRate ?? '', Validators.required],
      tax: [it?.taxRate === 'PROGRESSIVE' ? (it?.tax ?? null) : (null as number | null)],
      condition: [(it?.condition ?? 'WITHHOLD') as WhtCondition],
    });
  }

  protected addItem(): void {
    // รายการใหม่ตั้งค่าเหมือนรายการก่อนหน้า (วันที่/ประเภท/อัตรา/เงื่อนไข) — กรอกแค่จำนวนเงิน
    const last = this.items.at(this.items.length - 1)?.getRawValue();
    this.items.push(
      this.newItem(last ? { payDate: last.payDate, incomeType: last.incomeType, incomeNote: last.incomeNote, taxRate: last.taxRate, condition: last.condition } : undefined),
    );
  }

  protected removeItem(i: number): void {
    if (this.items.length > 1) this.items.removeAt(i);
  }

  protected itemValue(i: number) {
    return this.value().items?.[i];
  }

  protected setIncomeType(i: number, v: string): void {
    this.items.at(i).patchValue({ incomeType: v });
    this.items.at(i).get('incomeType')?.markAsTouched();
  }

  protected setCondition(i: number, c: WhtCondition): void {
    this.items.at(i).patchValue({ condition: c });
  }

  protected onRateChange(i: number): void {
    const g = this.items.at(i);
    if (g.get('taxRate')?.value !== 'PROGRESSIVE') g.patchValue({ tax: null });
  }

  // ---- ที่อยู่ ----
  protected setProvince(v: string): void {
    this.form.patchValue({ addrProvince: v, addrDistrict: '', addrSubdistrict: '', addrPostcode: '' });
  }

  protected setDistrict(v: string): void {
    this.form.patchValue({ addrDistrict: v, addrSubdistrict: '', addrPostcode: '' });
  }

  protected setSubdistrict(v: string): void {
    const zip = this.tambons().find((t) => t.n === v)?.z ?? '';
    this.form.patchValue({ addrSubdistrict: v, addrPostcode: zip });
  }

  // ---- เลือกข้อมูลที่บันทึกไว้ ----
  protected applyPayer(v: string): void {
    this.pickedPayer.set(v);
    if (!v) return;
    const [kind, id] = v.split(':');
    const src = kind === 'q'
      ? this.savedQuoters().find((q) => String(q.id) === id)
      : this.savedIssuers().find((i) => String(i.id) === id);
    if (!src) return;
    this.form.patchValue({ payerName: src.name, payerTaxId: src.taxId ?? '', payerAddress: src.address ?? '' });
    this.toast.info('เติมข้อมูลผู้มีหน้าที่หักภาษีแล้ว', src.name);
  }

  protected applyPayee(v: string): void {
    this.pickedPayee.set(v);
    if (!v) return;
    const c = this.pastCerts().find((x) => String(x.id) === v);
    if (!c) return;
    this.form.patchValue({
      payeeTaxId: c.payeeTaxId,
      payeeTitle: c.payeeTitle ?? '',
      payeeFirstName: c.payeeFirstName,
      payeeMiddleName: c.payeeMiddleName ?? '',
      payeeLastName: c.payeeLastName ?? '',
      addrBuilding: c.addrBuilding ?? '',
      addrRoom: c.addrRoom ?? '',
      addrFloor: c.addrFloor ?? '',
      addrVillage: c.addrVillage ?? '',
      addrNo: c.addrNo ?? '',
      addrMoo: c.addrMoo ?? '',
      addrSoi: c.addrSoi ?? '',
      addrYaek: c.addrYaek ?? '',
      addrRoad: c.addrRoad ?? '',
      addrProvince: c.addrProvince ?? '',
      addrDistrict: c.addrDistrict ?? '',
      addrSubdistrict: c.addrSubdistrict ?? '',
      addrPostcode: c.addrPostcode ?? '',
    });
    this.toast.info('เติมข้อมูลผู้ถูกหักภาษีแล้ว', payeeFullName(c));
  }

  // ---- บันทึก ----
  protected save(): void {
    this.errorMsg.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.errorMsg.set('กรุณากรอกข้อมูลให้ครบและถูกต้อง');
      return;
    }
    const raw = this.form.getRawValue();
    const missingNote = raw.items.findIndex((it) => it.incomeType === 'OTHER' && !it.incomeNote?.trim());
    if (missingNote >= 0) {
      this.errorMsg.set(`รายการที่ ${missingNote + 1}: เลือก "อื่นๆ" แล้ว กรุณาระบุประเภทเงินได้`);
      return;
    }
    const missingTax = raw.items.findIndex((it) => it.taxRate === 'PROGRESSIVE' && (it.tax === null || it.tax === undefined || `${it.tax}` === ''));
    if (missingTax >= 0) {
      this.errorMsg.set(`รายการที่ ${missingTax + 1}: อัตราก้าวหน้า กรุณากรอกจำนวนเงินภาษีที่หัก`);
      return;
    }

    const s = (v: string | null | undefined) => (v ?? '').trim() || null;
    const payload: WhtCertificateRequest = {
      bookNo: s(raw.bookNo),
      certNo: s(raw.certNo),
      sequenceNo: s(raw.sequenceNo),
      formType: raw.formType,
      issueDate: raw.issueDate,
      payerName: raw.payerName.trim(),
      payerTaxId: s(raw.payerTaxId),
      payerAddress: s(raw.payerAddress),
      payeeTaxId: raw.payeeTaxId.trim(),
      payeeTitle: s(raw.payeeTitle),
      payeeFirstName: raw.payeeFirstName.trim(),
      payeeMiddleName: s(raw.payeeMiddleName),
      payeeLastName: s(raw.payeeLastName),
      addrBuilding: s(raw.addrBuilding),
      addrRoom: s(raw.addrRoom),
      addrFloor: s(raw.addrFloor),
      addrVillage: s(raw.addrVillage),
      addrNo: s(raw.addrNo),
      addrMoo: s(raw.addrMoo),
      addrSoi: s(raw.addrSoi),
      addrYaek: s(raw.addrYaek),
      addrRoad: s(raw.addrRoad),
      addrProvince: s(raw.addrProvince),
      addrDistrict: s(raw.addrDistrict),
      addrSubdistrict: s(raw.addrSubdistrict),
      addrPostcode: s(raw.addrPostcode),
      items: raw.items.map((it) => ({
        payDate: it.payDate,
        incomeType: it.incomeType as WhtIncomeType,
        incomeNote: it.incomeType === 'OTHER' ? s(it.incomeNote) : null,
        amount: Number(it.amount),
        taxRate: it.taxRate,
        tax: it.taxRate === 'PROGRESSIVE' ? Number(it.tax) : null,
        condition: it.condition,
      })),
    };

    this.saving.set(true);
    const id = this.editingId();
    const req$ = id ? this.service.update(id, payload) : this.service.create(payload);
    req$.subscribe({
      next: (res) => {
        this.saving.set(false);
        this.draftService.clear();
        this.toast.success(id ? 'แก้ไขหนังสือรับรองแล้ว' : 'บันทึกหนังสือรับรองแล้ว', payeeFullName(res));
        this.router.navigate(['/wht', res.id, 'report']);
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
    this.loadingCert.set(true);
    this.editingId.set(id);
    this.draftService.clear();
    this.service.get(id).subscribe({
      next: (c) => {
        this.form.patchValue({
          bookNo: c.bookNo ?? '',
          certNo: c.certNo ?? '',
          sequenceNo: c.sequenceNo ?? '',
          formType: c.formType,
          issueDate: c.issueDate,
          payerName: c.payerName,
          payerTaxId: c.payerTaxId ?? '',
          payerAddress: c.payerAddress ?? '',
          payeeTaxId: c.payeeTaxId,
          payeeTitle: c.payeeTitle ?? '',
          payeeFirstName: c.payeeFirstName,
          payeeMiddleName: c.payeeMiddleName ?? '',
          payeeLastName: c.payeeLastName ?? '',
          addrBuilding: c.addrBuilding ?? '',
          addrRoom: c.addrRoom ?? '',
          addrFloor: c.addrFloor ?? '',
          addrVillage: c.addrVillage ?? '',
          addrNo: c.addrNo ?? '',
          addrMoo: c.addrMoo ?? '',
          addrSoi: c.addrSoi ?? '',
          addrYaek: c.addrYaek ?? '',
          addrRoad: c.addrRoad ?? '',
          addrProvince: c.addrProvince ?? '',
          addrDistrict: c.addrDistrict ?? '',
          addrSubdistrict: c.addrSubdistrict ?? '',
          addrPostcode: c.addrPostcode ?? '',
        });
        this.setItems(c.items.map((it) => this.newItem(it)));
        this.loadingCert.set(false);
      },
      error: () => {
        this.loadingCert.set(false);
        this.errorMsg.set('โหลดหนังสือรับรองไม่สำเร็จ');
      },
    });
  }

  private restore(draft: Record<string, unknown>): void {
    const items = (draft['items'] as any[]) ?? [];
    if (items.length) this.setItems(items.map((it) => this.newItem(it)));
    const { items: _ignored, ...rest } = draft;
    this.form.patchValue(rest as any);
  }

  private setItems(groups: ReturnType<WhtForm['newItem']>[]): void {
    const arr = this.items;
    arr.clear();
    groups.forEach((g) => arr.push(g));
    if (arr.length === 0) arr.push(this.newItem());
  }

  protected formatMoney(v: number): string {
    return v.toLocaleString('th-TH', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }

  private today(): string {
    // วันที่ตามเวลาเครื่อง (ไม่ใช่ UTC) — หลังเที่ยงคืนไทยแต่ก่อน 7 โมงเช้า toISOString จะได้วันก่อนหน้า
    const d = new Date();
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  }
}
