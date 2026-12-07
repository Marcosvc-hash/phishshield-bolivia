import { formatearPuntaje, truncarPuntaje } from './puntaje';

describe('puntaje', () => {
  it('trunca a un decimal: un sospechoso nunca se ve como 70', () => {
    expect(formatearPuntaje(69.64, 'en-US')).toBe('69.6');
    expect(formatearPuntaje(69.99, 'en-US')).toBe('69.9');
    expect(formatearPuntaje(39.94, 'en-US')).toBe('39.9');
  });

  it('siempre muestra un decimal', () => {
    expect(formatearPuntaje(70, 'en-US')).toBe('70.0');
    expect(formatearPuntaje(0, 'en-US')).toBe('0.0');
    expect(formatearPuntaje(100, 'en-US')).toBe('100.0');
  });

  it('no se equivoca por la coma flotante', () => {
    expect(truncarPuntaje(0.29)).toBe(0.2);
    expect(truncarPuntaje(4.35)).toBe(4.3);
    expect(truncarPuntaje(57.71)).toBe(57.7);
    expect(truncarPuntaje(0.3)).toBe(0.3);
  });

  it('sin valor muestra una raya', () => {
    expect(formatearPuntaje(null, 'en-US')).toBe('—');
    expect(formatearPuntaje(undefined, 'en-US')).toBe('—');
  });
});
