import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { VatMode } from '../../shared/document/vat';
import { NumberOwner, ownerParams } from '../../shared/document/auto-number';
import { PaymentMethod } from '../../shared/document/payment';

/** ใบเสร็จรับเงิน — ช่องเดียวกับใบแจ้งหนี้ทุกอย่าง ต่างแค่เลขที่เป็น receiptNo และเก็บแยกตาราง */
export interface ReceiptItemDto {
  description: string;
  quantity: number;
  unitPrice: number;
  lineTotal?: number;
}

export interface ReceiptRequest {
  receiptNo: string;
  poNo?: string | null;
  project?: string | null;
  issueDate: string;          // ISO yyyy-MM-dd
  dueDate?: string | null;
  issuerName: string;
  issuerTaxId?: string | null;
  /** รหัสสาขา 5 หลัก: 00000 = สำนักงานใหญ่ · null = ไม่ระบุ (ดู shared/document/branch.ts) */
  issuerBranch?: string | null;
  issuerAddress?: string | null;
  issuerEmail?: string | null;
  issuerPhone?: string | null;
  recipientName: string;
  recipientTaxId?: string | null;
  recipientBranch?: string | null;
  recipientAddress?: string | null;
  recipientPhone?: string | null;
  whtRate: number;
  vatMode: VatMode;
  vatRate: number;
  /** ออกเป็น "ใบเสร็จรับเงิน/ใบกำกับภาษี" — ไม่มี VAT แล้ว backend บังคับเป็น false */
  taxInvoice: boolean;
  paymentMethod?: PaymentMethod | null;
  chequeBank?: string | null;
  chequeBranch?: string | null;
  chequeNo?: string | null;
  chequeDate?: string | null;  // ISO yyyy-MM-dd
  items: ReceiptItemDto[];
}

export interface ReceiptResponse extends ReceiptRequest {
  id: number;
  subTotal: number;          // ยอดรวมย่อย (ผลรวมรายการ)
  beforeVat: number;         // ราคาก่อนภาษีมูลค่าเพิ่ม (ฐานคิดภาษีหัก ณ ที่จ่าย)
  vatAmount: number;
  whtAmount: number;
  netTotal: number;          // จำนวนเงินที่ชำระ = ทั้งหมด − ภาษีหัก
  grandTotal: number;        // ทั้งหมด (รวม VAT)
  createdAt: string;
  items: ReceiptItemDto[];
}

@Injectable({ providedIn: 'root' })
export class ReceiptService {
  private http = inject(HttpClient);
  private base = '/api/receipts';

  create(payload: ReceiptRequest): Observable<ReceiptResponse> {
    return this.http.post<ReceiptResponse>(this.base, payload);
  }

  update(id: number, payload: ReceiptRequest): Observable<ReceiptResponse> {
    return this.http.put<ReceiptResponse>(`${this.base}/${id}`, payload);
  }

  get(id: number): Observable<ReceiptResponse> {
    return this.http.get<ReceiptResponse>(`${this.base}/${id}`);
  }

  list(): Observable<ReceiptResponse[]> {
    return this.http.get<ReceiptResponse[]>(this.base);
  }

  /** เลขรันถัดไป (เลขที่ใบเสร็จ + หมายเลขสั่งซื้อ) ของผู้ออกรายนั้น — รันแยกจากใบแจ้งหนี้ และแยกตามผู้ออก */
  nextNumbers(issuer: NumberOwner): Observable<{ receiptNo: string; poNo: string }> {
    return this.http.get<{ receiptNo: string; poNo: string }>(`${this.base}/next-numbers`, {
      params: ownerParams('issuer', issuer),
    });
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
