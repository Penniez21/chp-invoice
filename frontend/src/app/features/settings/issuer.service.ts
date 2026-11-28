import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface Issuer {
  id: number;
  name: string;
  taxId: string | null;
  /** รหัสสาขา 5 หลัก: 00000 = สำนักงานใหญ่ · null = ไม่ระบุ (ใช้บนใบกำกับภาษี) */
  branch: string | null;
  address: string | null;
  email: string | null;
  phone: string | null;
  /** เลขที่เอกสารของผู้ออกรายนี้ — แต่ละรายรันเลขของตัวเอง (คำนำหน้า + เลขของใบแรก) */
  invoicePrefix: string;
  invoiceStart: number;
  receiptPrefix: string;
  receiptStart: number;
}

type IssuerNumbering = 'invoicePrefix' | 'invoiceStart' | 'receiptPrefix' | 'receiptStart';

/** ช่องเลขที่ไม่ส่งมา = สร้างใหม่ใช้ค่าเริ่มต้น / แก้ไขคงค่าเดิม (เช่นปุ่ม "บันทึกผู้ออก" ในหน้ารายงาน) */
export type IssuerPayload = Omit<Issuer, 'id' | IssuerNumbering> & Partial<Pick<Issuer, IssuerNumbering>>;

@Injectable({ providedIn: 'root' })
export class IssuerService {
  private http = inject(HttpClient);
  private base = '/api/issuers';

  list(): Observable<Issuer[]> {
    return this.http.get<Issuer[]>(this.base);
  }

  create(payload: IssuerPayload): Observable<Issuer> {
    return this.http.post<Issuer>(this.base, payload);
  }

  update(id: number, payload: IssuerPayload): Observable<Issuer> {
    return this.http.put<Issuer>(`${this.base}/${id}`, payload);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
