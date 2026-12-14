import type { DashboardData } from './charts/dashboard';

/**
 * Запускает графики дашборда, если на странице есть данные.
 * ECharts загружается отдельным чанком, поэтому страницы без графиков его не тянут.
 */
export async function initDashboard(): Promise<void> {
  const element = document.getElementById('dashboard-data');
  if (!element) {
    return;
  }
  let data: DashboardData;
  try {
    data = JSON.parse(element.textContent ?? '{}') as DashboardData;
  } catch (error) {
    console.error('Не удалось прочитать данные дашборда', error);
    return;
  }
  const charts = await import('./charts/dashboard');
  charts.renderDashboard(data);
}
