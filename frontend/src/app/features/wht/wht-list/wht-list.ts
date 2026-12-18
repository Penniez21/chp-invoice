import { Component, computed, inject, signal } from '@angular/core';
import { Icon } from '../../../shared/icon/icon';
import { Router, RouterLink } from '@angular/router';
import { WhtCertificate, WhtService } from '../wht.service';
import { Spinner } from '../../../shared/spinner/spinner';
import { Pagination } from '../../../shared/pagination/pagination';
import { createPaginator } from '../../../shared/pagination/paginator';
import { ToastService } from '../../../shared/toast/toast.service';
import { ConfirmService } from '../../../shared/confirm/confirm.service';
import { apiErrorMessage } from '../../../core/api-error';
import { formatDateBE } from '../../../shared/date-format';
import { WHT_FORM_TYPES, payeeFullName } from '../wht-options';

/** หน้า "ภาษีหัก ณ ที่จ่าย → รายการหนังสือรับรอง" */
@Component({
  selector: 'app-wht-list',
  imports: [RouterLink, Spinner, Pagination, Icon],
  templateUrl: './wht-list.html',
})
export class WhtList {
  private service = inject(WhtService);
  private router = inject(Router);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmService);

  protected readonly certs = signal<WhtCertificate[]>([]);
  protected readonly loading = signal(true);
  protected readonly deletingId = signal<number | null>(null);
  protected readonly query = signal('');

  protected readonly payeeName = payeeFullName;
  protected readonly formatDate = formatDateBE;

  protected readonly filtered = computed(() => {
    const q = this.query().trim().toLowerCase();
    if (!q) return this.certs();
    return this.certs().filter(
      (c) =>
        payeeFullName(c).toLowerCase().includes(q) ||
        c.payeeTaxId.includes(q) ||
        (c.certNo ?? '').toLowerCase().includes(q) ||
        c.payerName.toLowerCase().includes(q),
    );
  });

  protected readonly pager = createPaginator(this.filtered);

  constructor() {
    this.service.list().subscribe({
      next: (l) => {
        this.certs.set(l);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  protected onQuery(v: string): void {
    this.query.set(v);
    this.pager.reset();
  }

  protected formLabel(c: WhtCertificate): string {
    return WHT_FORM_TYPES.find((f) => f.value === c.formType)?.label ?? '';
  }

  protected open(c: WhtCertificate): void {
    this.router.navigate(['/wht', c.id, 'report']);
  }

  protected async remove(c: WhtCertificate, ev: Event): Promise<void> {
    ev.stopPropagation();
    const ok = await this.confirm.ask({
      title: 'ลบหนังสือรับรองนี้?',
      message: 'ลบแล้วกู้คืนไม่ได้',
      detail: `${payeeFullName(c)} · ${formatDateBE(c.issueDate)}`,
      confirmText: 'ลบหนังสือรับรอง',
      danger: true,
    });
    if (!ok) return;
    this.deletingId.set(c.id);
    this.service.delete(c.id).subscribe({
      next: () => {
        this.deletingId.set(null);
        this.certs.update((l) => l.filter((x) => x.id !== c.id));
        this.toast.success('ลบหนังสือรับรองแล้ว', payeeFullName(c));
      },
      error: (e) => {
        this.deletingId.set(null);
        this.toast.error('ลบไม่สำเร็จ', apiErrorMessage(e, 'ลองใหม่อีกครั้ง'));
      },
    });
  }

  protected money(v: number | null | undefined): string {
    return (v ?? 0).toLocaleString('th-TH', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }
}
