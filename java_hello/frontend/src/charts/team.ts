import { onThemeChange } from '../theme';
import { markChart, mount, type ChartHandle } from './mount';
import type { Palette } from './palette';
import { percentRange } from './scale';

export interface TeamMetric {
  name: string;
  category: string;
  weight: number;
  level: string;
  value: number;
}

export interface TeamMonth {
  year: number;
  month: number;
  percent: number | null;
  metrics: TeamMetric[];
}

export interface TeamData {
  months: TeamMonth[];
}

const LEVEL_SCORE: Record<string, number> = {
  PRO: 4,
  OTHER: 3,
  PASSED: 2,
  FAILED: 1,
  UNDEFINED: 0,
};

function tooltip(colors: Palette) {
  return {
    backgroundColor: colors.surface,
    borderColor: colors.border,
    textStyle: { color: colors.text },
  };
}

function periodLabel(month: TeamMonth): string {
  return `${month.year}-${String(month.month).padStart(2, '0')}`;
}

/**
 * Строит графики команды: динамику балла по месяцам и radar метрик последнего месяца.
 */
export function renderTeam(data: TeamData): void {
  const trend = document.querySelector<HTMLElement>('[data-chart="team-trend"]');
  const radar = document.querySelector<HTMLElement>('[data-chart="team-radar"]');
  const latest = data.months.at(-1);
  const handles: ChartHandle[] = [];

  if (trend) {
    const values = data.months.map((month) =>
      month.percent === null ? null : Number(month.percent.toFixed(2)),
    );
    const defined = values.filter((value): value is number => value !== null);
    if (defined.length === 0) {
      markChart(trend, 'empty');
    } else {
      const range = percentRange(defined);
      handles.push(
        mount(trend, (colors) => ({
          backgroundColor: 'transparent',
          textStyle: { color: colors.text },
          grid: { left: 8, right: 28, top: 28, bottom: 8, containLabel: true },
          tooltip: { trigger: 'axis', ...tooltip(colors) },
          xAxis: {
            type: 'category',
            data: data.months.map(periodLabel),
            axisLabel: { color: colors.muted },
            axisLine: { lineStyle: { color: colors.border } },
          },
          yAxis: {
            type: 'value',
            min: range.min,
            max: range.max,
            axisLabel: { color: colors.muted },
            splitLine: { lineStyle: { color: colors.border } },
          },
          series: [
            {
              type: 'line',
              name: 'Балл команды',
              smooth: true,
              connectNulls: false,
              symbolSize: 8,
              lineStyle: { width: 3, color: colors.accent },
              itemStyle: { color: colors.accent },
              areaStyle: { color: colors.accent, opacity: 0.12 },
              label: { show: true, position: 'top', color: colors.text, formatter: '{c}' },
              data: values,
            },
          ],
        })),
      );
    }
  }

  if (radar) {
    if (!latest || latest.metrics.length === 0) {
      markChart(radar, 'empty');
    } else {
      handles.push(
        mount(radar, (colors) => ({
          backgroundColor: 'transparent',
          textStyle: { color: colors.text },
          tooltip: {
            trigger: 'item',
            ...tooltip(colors),
            formatter: () =>
              latest.metrics.map((metric) => `${metric.name}: ${metric.level}`).join('<br>'),
          },
          radar: {
            indicator: latest.metrics.map((metric) => ({ name: metric.name, max: 4 })),
            axisName: { color: colors.text },
            splitLine: { lineStyle: { color: colors.border } },
            splitArea: { areaStyle: { color: ['transparent'] } },
            axisLine: { lineStyle: { color: colors.border } },
          },
          series: [
            {
              type: 'radar',
              name: 'Уровни метрик',
              symbolSize: 6,
              lineStyle: { width: 2, color: colors.accent },
              itemStyle: { color: colors.accent },
              areaStyle: { color: colors.accent, opacity: 0.2 },
              data: [
                {
                  value: latest.metrics.map((metric) => LEVEL_SCORE[metric.level] ?? 0),
                  name: periodLabel(latest),
                },
              ],
            },
          ],
        })),
      );
    }
  }

  onThemeChange(() => handles.forEach((handle) => handle.redraw()));
}
