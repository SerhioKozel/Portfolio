import type { EChartsCoreOption } from 'echarts/core';
import { echarts, type EChartsInstance } from './echarts';
import { palette, type Palette } from './palette';

export interface ChartHandle {
  redraw: () => void;
  dispose: () => void;
}

export type ChartState = 'loading' | 'ready' | 'error' | 'empty';

const STATUS_CLASS = 'chart-status';
const LOADING_TEXT = 'Загрузка графика…';
const ERROR_TEXT = 'Не удалось построить график';
const EMPTY_TEXT = 'Нет данных для графика';

function statusElement(container: HTMLElement): HTMLElement {
  const existing = container.querySelector<HTMLElement>(`.${STATUS_CLASS}`);
  if (existing) {
    return existing;
  }
  const element = document.createElement('p');
  element.className = STATUS_CLASS;
  container.append(element);
  return element;
}

/**
 * Показывает состояние графика в контейнере. Готовность и тема остаются
 * в data-атрибутах: по ним ориентируются e2e-тесты.
 */
export function markChart(container: HTMLElement, state: Exclude<ChartState, 'loading' | 'ready'>): void {
  container.dataset.chartState = state;
  const element = statusElement(container);
  element.textContent = state === 'empty' ? EMPTY_TEXT : ERROR_TEXT;
  element.setAttribute('role', state === 'empty' ? 'status' : 'alert');
  element.hidden = false;
}

/**
 * Создаёт график в контейнере и перерисовывает его при смене темы.
 * Пока график не готов, в контейнере видно состояние загрузки, ошибки или пустых данных.
 */
export function mount(container: HTMLElement, build: (colors: Palette) => EChartsCoreOption): ChartHandle {
  container.dataset.chartState = 'loading';
  const status = statusElement(container);
  status.textContent = LOADING_TEXT;
  status.setAttribute('role', 'status');
  status.hidden = false;

  let chart: EChartsInstance | undefined;

  const redraw = (): void => {
    try {
      chart ??= echarts.init(container, undefined, { renderer: 'canvas' });
      chart.setOption(build(palette()), { notMerge: true });
      container.dataset.chartTheme = document.documentElement.dataset.theme ?? 'light';
      container.dataset.chartState = 'ready';
      status.hidden = true;
    } catch (error) {
      console.error('Не удалось построить график', error);
      markChart(container, 'error');
    }
  };

  const onResize = (): void => chart?.resize();

  const dispose = (): void => {
    window.removeEventListener('resize', onResize);
    chart?.dispose();
    chart = undefined;
  };

  redraw();
  window.addEventListener('resize', onResize);
  window.addEventListener('pagehide', dispose, { once: true });
  return { redraw, dispose };
}
