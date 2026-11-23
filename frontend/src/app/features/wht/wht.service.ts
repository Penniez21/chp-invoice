import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** แบบที่ติ๊กใน "ลำดับที่ ... ในแบบ" ของหนังสือรับรอง 50 ทวิ */
export type WhtFormType = 'PND1A' | 'PND1A_SPECIAL' | 'PND2' | 'PND3' | 'PND2A' | 'PND3A' | 'PND53';

/** ประเภทเงินได้ตามหน้ากรอก ภ.ง.ด.3 ของกรมสรรพากร — ชื่อไทยดู wht-options.ts */
export type WhtIncomeType =
  | 'PROF_FINE_ARTS' | 'PROF_ACCOUNTING' | 'PROF_ARCHITECTURE' | 'PROF_ENGINEERING' | 'PROF_MEDICAL' | 'PROF_LAW'
  | 'SERVICE' | 'TRANSPORT' | 'PROMOTION_PRIZE' | 'ADVERTISING' | 'FOREIGN_PERFORMER' | 'CONTEST_PRIZE'
  | 'HIRE_OF_WORK' | 'RENTAL' | 'OTHER';

/** เงื่อนไข: หัก ณ ที่จ่าย / ออกให้ตลอดไป / ออกให้ครั้งเดียว */
export type WhtCondition = 'WITHHOLD' | 'ALWAYS' | 'ONCE';

export interface WhtItem {
  payDate: string; // ISO yyyy-MM-dd (ค.ศ.) — แสดงเป็น พ.ศ.
  incomeType: WhtIncomeType;
  /** ข้อความ "อื่น ๆ (ระบุ)" — ใช้เฉพาะ OTHER */
  incomeNote?: string | null;
  amount: number;
  /** 0.5 / 0.75 / 1 / 2 / 3 / 5 / 10 / 15 / NONE / PROGRESSIVE */
  taxRate: string;
  /** ส่งไปเฉพาะอัตราก้าวหน้า (กรอกเอง) — อัตราอื่น backend คำนวณให้ */
  tax?: number | null;
  condition: WhtCondition;
}

/** ช่องที่อยู่ของผู้ถูกหักภาษีแยกตามหน้ากรอก ภ.ง.ด.3 */
export interface WhtPayeeAddress {
  addrBuilding?: string | null;
  addrRoom?: string | null;
  addrFloor?: string | null;
  addrVillage?: string | null;
  addrNo?: string | null;
  addrMoo?: string | null;
  addrSoi?: string | null;
  addrYaek?: string | null;
  addrRoad?: string | null;
  addrProvince?: string | null;
  addrDistrict?: string | null;
  addrSubdistrict?: string | null;
  addrPostcode?: string | null;
}

export interface WhtPayee extends WhtPayeeAddress {
  payeeTaxId: string;
  payeeTitle?: string | null;
  payeeFirstName: string;
  payeeMiddleName?: string | null;
  payeeLastName?: string | null;
}

export interface WhtCertificateRequest extends WhtPayee {
  bookNo?: string | null;
  certNo?: string | null;
  sequenceNo?: string | null;
  formType: WhtFormType;
  issueDate: string; // วันที่ออกหนังสือรับรอง
  payerName: string;
  payerTaxId?: string | null;
  payerAddress?: string | null;
  items: WhtItem[];
}

export interface WhtCertificate extends WhtCertificateRequest {
  id: number;
  totalAmount: number;
  totalTax: number;
  createdAt: string;
  items: (WhtItem & { tax: number })[];
}

@Injectable({ providedIn: 'root' })
export class WhtService {
  private http = inject(HttpClient);
  private base = '/api/wht-certificates';

  list(): Observable<WhtCertificate[]> {
    return this.http.get<WhtCertificate[]>(this.base);
  }

  get(id: number): Observable<WhtCertificate> {
    return this.http.get<WhtCertificate>(`${this.base}/${id}`);
  }

  create(payload: WhtCertificateRequest): Observable<WhtCertificate> {
    return this.http.post<WhtCertificate>(this.base, payload);
  }

  update(id: number, payload: WhtCertificateRequest): Observable<WhtCertificate> {
    return this.http.put<WhtCertificate>(`${this.base}/${id}`, payload);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
