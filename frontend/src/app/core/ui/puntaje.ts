import { LOCALE_ID, Pipe, PipeTransform, inject } from '@angular/core';
import { formatNumber } from '@angular/common';

/**
 * El puntaje de riesgo con un decimal, TRUNCADO (no redondeado).
 *
 * Redondear hace que un 69,64 (sospechoso) se lea "70", y 70 es el umbral de
 * phishing; con un decimal redondeado, 69,96 tambien se veria "70,0". Truncado,
 * lo que se ve nunca cruza un umbral que el puntaje real no cruzo:
 * 69,64 -> 69,6 y 69,99 -> 69,9.
 *
 * Se trabaja en centesimos enteros para evitar errores de coma flotante
 * (0,29 x 10 = 2,8999...).
 */
export function truncarPuntaje(valor: number): number {
  const centesimos = Math.round(valor * 100);
  return Math.floor(centesimos / 10) / 10;
}

export function formatearPuntaje(valor: number | null | undefined, locale: string): string {
  if (valor === null || valor === undefined || Number.isNaN(Number(valor))) {
    return '—';
  }
  return formatNumber(truncarPuntaje(Number(valor)), locale, '1.1-1');
}

/** Uso: {{ analisis.nivelRiesgo | puntaje }}. El mismo formato en todas las pantallas. */
@Pipe({ name: 'puntaje' })
export class PuntajePipe implements PipeTransform {
  private readonly locale = inject(LOCALE_ID);

  transform(valor: number | null | undefined): string {
    return formatearPuntaje(valor, this.locale);
  }
}
