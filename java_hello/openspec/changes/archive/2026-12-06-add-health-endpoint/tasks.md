# Tasks

## 1. Контракт health-эндпоинта

- [x] 1.1 Подтвердить, что `GET /api/v1/health` возвращает `200` и JSON `{"status":"UP","application":"metrics-calculator"}`; проверка — `HealthApiIntegrationTest`
- [x] 1.2 Подтвердить, что поле `application` берётся из `spring.application.name`; проверка — тот же интеграционный тест и `src/main/resources/application.yml`

## 2. Документация

- [x] 2.1 Описать health в `docs/procedures/run-web-service.md` и `README.md`; проверка — раздел «Проверка доступности» и команда `curl`
- [x] 2.2 Зафиксировать решение D-47 в `docs/state/decisions.md` и запись в `docs/state/status.md`; проверка — поиск `D-47` и `health`

## 3. Итоговая проверка

- [x] 3.1 Запустить `mvn -B clean test`; ожидается 209 тестов, 0 падений, Checkstyle 0, JaCoCo пройден
- [x] 3.2 Запустить сервис и выполнить `curl http://localhost:9090/api/v1/health`; ожидается `200` и `{"status":"UP","application":"metrics-calculator"}`
- [x] 3.3 Проверить, что `/v3/api-docs` содержит `/api/v1/health` и схему `HealthResponse`; выполнено вручную

## Workflow follow-up

- Архивировать изменение после ревью и синхронизировать требование в `openspec/specs/metrics-report-api/spec.md`.
- Проверить `openspec validate --all` после архивации.
