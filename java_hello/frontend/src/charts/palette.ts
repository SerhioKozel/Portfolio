/**
 * Цвета графиков берутся из CSS-переменных текущей темы, поэтому при переключении
 * темы достаточно перерисовать график.
 */
export interface Palette {
  text: string;
  muted: string;
  border: string;
  surface: string;
  accent: string;
  ok: string;
  categories: string[];
  levels: Record<string, string>;
}

function read(name: string, fallback: string): string {
  const value = getComputedStyle(document.documentElement).getPropertyValue(name).trim();
  return value || fallback;
}

export function palette(): Palette {
  return {
    text: read('--text', '#16202c'),
    muted: read('--muted', '#5b6b7c'),
    border: read('--border', '#d9e2ec'),
    surface: read('--surface', '#ffffff'),
    accent: read('--accent', '#1f5fa8'),
    ok: read('--ok', '#157347'),
    categories: [read('--accent', '#1f5fa8'), read('--ok', '#157347')],
    levels: {
      PRO: read('--pro-bg', '#15803d'),
      OTHER: read('--other-bg', '#1e40af'),
      PASSED: read('--passed-text', '#146c43'),
      FAILED: read('--failed-text', '#a11d1d'),
      UNDEFINED: read('--muted', '#5b6b7c'),
    },
  };
}
