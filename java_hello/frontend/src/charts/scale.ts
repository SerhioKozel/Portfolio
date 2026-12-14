/**
 * Общие правила осей графиков. Диапазон строится по значениям, чтобы одна точка
 * не растягивала шкалу на 0–100, но остаётся в допустимых границах процентов.
 */
export function percentRange(values: number[]): { min: number; max: number } {
  if (values.length === 0) {
    return { min: 0, max: 100 };
  }
  const low = Math.min(...values);
  const high = Math.max(...values);
  const padding = Math.max(5, (high - low) * 0.2);
  const min = Math.max(0, Math.floor(low - padding));
  const max = Math.min(100, Math.ceil(high + padding));
  if (max - min < 10) {
    return { min: Math.max(0, min - 5), max: Math.min(100, max + 5) };
  }
  return { min, max };
}
