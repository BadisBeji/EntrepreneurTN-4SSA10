import { Pipe, PipeTransform } from '@angular/core';
@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  transform(value: number | null | undefined): string {
    return value == null
      ? '—'
      : new Intl.NumberFormat('fr-TN', {
          style: 'currency',
          currency: 'TND',
          minimumFractionDigits: 3,
          maximumFractionDigits: 3,
        }).format(value);
  }
}
@Pipe({ name: 'appDate' })
export class AppDatePipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    return value
      ? new Intl.DateTimeFormat('fr-TN', { dateStyle: 'medium' }).format(new Date(value))
      : '—';
  }
}
