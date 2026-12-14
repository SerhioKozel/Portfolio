import { onThemeChange } from '../theme';
import { markChart, mount, type ChartHandle } from './mount';
import type { Palette } from './palette';
import { percentRange } from './scale';

export interface DashboardTeam {
  name: string;
  averagePercent: number | null;
  verdict: string | null;
}

export interface DashboardTrend {
  year: number;
  month: number;
  averagePercent: number;
  measurements: number;
}

export interface DashboardLevel {
  level: string;
  count: number;
}

export interface DashboardCategory {
  category: string;
  count: number;
}

export interface DashboardData {
  teams: DashboardTeam[];
  trends: DashboardTrend[];
  levels: DashboardLevel[];
  categories: DashboardCategory[];
}

function periodLabel(year: number, month: number): string {
  return `${year}-${String(month).padStart(2, '0')}`;
}

function tooltip(colors: Palette) {
  return {
    backgroundColor: colors.surface,
    borderColor: colors.border,
    textStyle: { color: colors.text },
  };
}

function pie(
  name: string,
  values: (colors: Palette) => Array<{ name: string; value: number; color: string }>,
) {
  return (colors: Palette) => ({
    backgroundColor: 'transparent',
    textStyle: { color: colors.text },
    tooltip: { trigger: 'item', ...tooltip(colors) },
    legend: { bottom: 0, textStyle: { color: colors.text } },
    series: [
      {
        type: 'pie',
        name,
        radius: ['30%', '52%'],
        center: ['50%', '44%'],
        avoidLabelOverlap: true,
        itemStyle: { borderColor: colors.surface, borderWidth: 2 },
        label: { color: colors.text, fontSize: 11, formatter: '{b}: {c}' },
        labelLine: { length: 6, length2: 6, lineStyle: { color: colors.muted } },
        data: values(colors).map((entry) => ({
          name: entry.name,
          value: entry.value,
          itemStyle: { color: entry.color },
        })),
      },
    ],
  });
}

/**
 * Строит четыре графика дашборда и перерисовывает их при смене темы.
 */
export function renderDashboard(data: DashboardData): void {
  const comparison = document.querySelector<HTMLElement>('[data-chart="team-comparison"]');
  const trend = document.querySelector<HTMLElement>('[data-chart="monthly-trend"]');
  const levels = document.querySelector<HTMLElement>('[data-chart="metric-levels"]');
  const categories = document.querySelector<HTMLElement>('[data-chart="category-balance"]');

  const measured = data.teams.filter(
    (team): team is DashboardTeam & { averagePercent: number } => team.averagePercent !== null,
  );
  const handles: ChartHandle[] = [];

  if (comparison) {
    if (measured.length === 0) {
      markChart(comparison, 'empty');
    } else {
      comparison.style.height = `${Math.max(280, measured.length * 28 + 60)}px`;
      handles.push(
        mount(comparison, (colors) => ({
          backgroundColor: 'transparent',
          textStyle: { color: colors.text },
          grid: { left: 8, right: 44, top: 16, bottom: 8, containLabel: true },
          tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' }, ...tooltip(colors) },
          xAxis: {
            type: 'value',
            max: 100,
            axisLabel: { color: colors.muted },
            splitLine: { lineStyle: { color: colors.border } },
          },
          yAxis: {
            type: 'category',
            data: measured.map((team) => team.name),
            axisLabel: { color: colors.text },
            axisLine: { lineStyle: { color: colors.border } },
          },
          series: [
            {
              type: 'bar',
              name: 'Средний балл',
              barMaxWidth: 18,
              itemStyle: { color: colors.accent, borderRadius: [0, 4, 4, 0] },
              label: { show: true, position: 'right', color: colors.text, formatter: '{c}' },
              data: measured.map((team) => Number(team.averagePercent.toFixed(2))),
            },
          ],
        })),
      );
    }
  }

  if (trend) {
    const values = data.trends.map((point) => Number(point.averagePercent.toFixed(2)));
    if (values.length === 0) {
      markChart(trend, 'empty');
    } else {
      const range = percentRange(values);
      handles.push(
        mount(trend, (colors) => ({
          backgroundColor: 'transparent',
          textStyle: { color: colors.text },
          grid: { left: 8, right: 28, top: 28, bottom: 8, containLabel: true },
          tooltip: { trigger: 'axis', ...tooltip(colors) },
          xAxis: {
            type: 'category',
            data: data.trends.map((point) => periodLabel(point.year, point.month)),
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
              name: 'Средний балл',
              smooth: true,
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

  if (levels) {
    if (data.levels.length === 0) {
      markChart(levels, 'empty');
    } else {
      handles.push(
        mount(
          levels,
          pie('Уровни', (colors) =>
            data.levels.map((level) => ({
              name: level.level,
              value: level.count,
              color: colors.levels[level.level] ?? colors.muted,
            })),
          ),
        ),
      );
    }
  }

  if (categories) {
    if (data.categories.length === 0) {
      markChart(categories, 'empty');
    } else {
      handles.push(
        mount(
          categories,
          pie('Категории', (colors) =>
            data.categories.map((category, index) => ({
              name: category.category === 'QUALITY' ? 'Качество' : 'DORA',
              value: category.count,
              color: colors.categories[index] ?? colors.accent,
            })),
          ),
        ),
      );
    }
  }

  onThemeChange(() => handles.forEach((handle) => handle.redraw()));
}
