const MAX_FILE_BYTES = 10 * 1024 * 1024;
const TOO_LARGE_TEXT = 'Файл больше 10 МБ. Выберите файл меньше.';
const SUBMIT_TEXT = 'Расчёт…';

/**
 * Состояние формы загрузки CSV: блокировка кнопки во время отправки
 * и клиентская проверка размера. Серверная проверка остаётся основной.
 */
export function initUploadForm(): void {
  const form = document.querySelector<HTMLFormElement>('[data-upload-form]');
  if (!form) {
    return;
  }
  const input = form.querySelector<HTMLInputElement>('input[type="file"]');
  const button = form.querySelector<HTMLButtonElement>('[data-upload-submit]');
  if (!button) {
    return;
  }
  const defaultLabel = button.textContent ?? 'Рассчитать';
  const error = document.getElementById('upload-error');

  const showError = (message: string | null): void => {
    if (!error) {
      return;
    }
    error.textContent = message ?? '';
    error.hidden = message === null;
  };

  const reset = (): void => {
    button.disabled = false;
    button.textContent = defaultLabel;
    form.removeAttribute('aria-busy');
  };

  input?.addEventListener('change', () => showError(null));

  form.addEventListener('submit', (event) => {
    const file = input?.files?.[0];
    if (file && file.size > MAX_FILE_BYTES) {
      event.preventDefault();
      showError(TOO_LARGE_TEXT);
      input?.focus();
      return;
    }
    showError(null);
    button.disabled = true;
    button.textContent = SUBMIT_TEXT;
    form.setAttribute('aria-busy', 'true');
  });

  window.addEventListener('pageshow', reset);
}
