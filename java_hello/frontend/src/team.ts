import type { TeamData } from './charts/team';

/**
 * Запускает графики команды, если на странице есть данные и контейнеры.
 */
export async function initTeam(): Promise<void> {
  const element = document.getElementById('team-data');
  if (!element) {
    return;
  }
  let data: TeamData;
  try {
    data = JSON.parse(element.textContent ?? '{}') as TeamData;
  } catch (error) {
    console.error('Не удалось прочитать данные команды', error);
    return;
  }
  const charts = await import('./charts/team');
  charts.renderTeam(data);
}
