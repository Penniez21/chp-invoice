import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { VatMode } from '../../shared/document/vat';

export type ExpenseCategory = 'MATERIAL' | 'LABOR' | 'TRANSPORT' | 'EQUIPMENT' | 'FUEL' | 'FOOD' | 'UTILITY' | 'OTHER';

export interface ExpenseRequest {
  expenseDate: string; // ISO yyyy-MM-dd (ค.ศ.)
  project: string;
  category: ExpenseCategory;
  description: string;
  /** ยอดที่กรอก — รวม VAT แล้วหรือยังดูที่ vatMode */
  amount: number;
  /** INCLUDED = ยอดรวม VAT แล้ว (VAT = ยอด × 7/107) · NONE = ไม่มี VAT — รายจ่ายไม่ใช้ EXCLUDED */
  vatMode: VatMode;
  note?: string | null;
}

export interface Expense extends ExpenseRequest {
  id: number;
  vatRate: number;
  beforeVat: number;
  vatAmount: number;
  /** ยอดจ่ายจริง (รวม VAT) — ยอดที่หน้าสรุปรวม */
  total: number;
  createdAt: string;
}

/** DAY = รายวันของเดือนหนึ่ง · MONTH = 12 เดือนของปีหนึ่ง · YEAR = ทุกปี */
export type SummaryGroup = 'DAY' | 'MONTH' | 'YEAR';

export interface ExpenseSummary {
  group: SummaryGroup;
  year: number | null;
  month: number | null;
  project: string | null;
  total: number;
  /** VAT รวมของช่วงนี้ (ภาษีซื้อ) */
  vat: number;
  count: number;
  /** key: yyyy-MM-dd (DAY) · yyyy-MM (MONTH) · yyyy (YEAR) — ปี ค.ศ. */
  buckets: { key: string; total: number; count: number }[];
  byCategory: { category: ExpenseCategory; total: number; count: number }[];
  byProject: { project: string; total: number; count: number }[];
}

@Injectable({ providedIn: 'root' })
export class ExpenseService {
  private http = inject(HttpClient);
  private base = '/api/expenses';

  list(filter: { from?: string; to?: string; project?: string | null } = {}): Observable<Expense[]> {
    let params = new HttpParams();
    if (filter.from) params = params.set('from', filter.from);
    if (filter.to) params = params.set('to', filter.to);
    if (filter.project) params = params.set('project', filter.project);
    return this.http.get<Expense[]>(this.base, { params });
  }

  summary(group: SummaryGroup, opts: { year?: number; month?: number; project?: string | null }): Observable<ExpenseSummary> {
    let params = new HttpParams().set('group', group);
    if (opts.year) params = params.set('year', opts.year);
    if (opts.month) params = params.set('month', opts.month);
    if (opts.project) params = params.set('project', opts.project);
    return this.http.get<ExpenseSummary>(`${this.base}/summary`, { params });
  }

  /** ชื่อโครงการจากรายจ่าย + ใบแจ้งหนี้/ใบเสร็จ/ใบเสนอราคา — สำหรับช่องเลือกโครงการ */
  projects(): Observable<string[]> {
    return this.http.get<string[]>(`${this.base}/projects`);
  }

  get(id: number): Observable<Expense> {
    return this.http.get<Expense>(`${this.base}/${id}`);
  }

  create(payload: ExpenseRequest): Observable<Expense> {
    return this.http.post<Expense>(this.base, payload);
  }

  update(id: number, payload: ExpenseRequest): Observable<Expense> {
    return this.http.put<Expense>(`${this.base}/${id}`, payload);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
