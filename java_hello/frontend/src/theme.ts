/**
 * Светлая и тёмная темы. Начальную тему выставляет ранний inline-скрипт в <head>,
 * здесь — переключатель, сохранение выбора и уведомление графиков.
 */
export type Theme = 'light' | 'dark';

export const THEME_EVENT = 'metrics:themechange';

const STORAGE_KEY = 'metrics-theme';

/**
 * Возвращает тему, уже выставленную ранним скриптом в data-theme.
 */
export function currentTheme(): Theme {
  return document.documentElement.dataset.theme === 'dark' ? 'dark' : 'light';
}

function toggleLabel(theme: Theme): string {
  return theme === 'dark' ? 'Включить светлую тему' : 'Включить тёмную тему';
}

/**
 * Подключает переключатель на текущей странице. Кнопки может не быть —
 * тогда страница просто сообщает, что тема готова.
 */
export function initThemeToggle(): void {
  const button = document.querySelector<HTMLButtonElement>('[data-theme-toggle]');
  let theme = currentTheme();

  const applyLabel = (): void => {
    if (!button) {
      return;
    }
    const label = toggleLabel(theme);
    button.setAttribute('aria-label', label);
    button.setAttribute('title', label);
  };

  applyLabel();
  document.documentElement.dataset.themeReady = 'true';

  button?.addEventListener('click', () => {
    theme = theme === 'dark' ? 'light' : 'dark';
    document.documentElement.dataset.theme = theme;
    localStorage.setItem(STORAGE_KEY, theme);
    applyLabel();
    document.dispatchEvent(new CustomEvent<{ theme: Theme }>(THEME_EVENT, { detail: { theme } }));
  });
}

/**
 * Вызывает обработчик после каждой смены темы.
 */
export function onThemeChange(listener: (theme: Theme) => void): void {
  document.addEventListener(THEME_EVENT, (event) => {
    listener((event as CustomEvent<{ theme: Theme }>).detail.theme);
  });
}
