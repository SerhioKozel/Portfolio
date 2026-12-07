# Proposal

## Why

Задание HW-2026-12-03 требует перевести существующий CLI-калькулятор метрик качества и DORA в веб-сервис на Spring Boot с REST-ручкой и спецификацией Swagger/OpenAPI. Сейчас расчёт доступен только через `Main`/`App` и локальный CSV-файл, поэтому внешние клиенты не могут получить отчёт по HTTP и ознакомиться с контрактом через Swagger UI.

## What Changes

- Добавляется отдельное Spring Boot-приложение `by.strimka.web.WebApplication`; CLI `Main`/`App` и контракт кодов выхода 0–4 сохраняются без изменений.
- Появляется `POST /api/v1/reports`: приём CSV в `multipart/form-data` (часть `file`), расчёт тем же кодом, что и в CLI, и JSON-ответ с отчётом.
- Полный и частичный отчёт возвращаются с `200`: при частичном отчёте в теле есть `report`, `errors` и `excludedTeams`.
- Ошибка файла или отсутствие оцениваемых команд дают `400` в формате `ProblemDetail`; превышение лимита размера — `413`; внутренняя ошибка расчёта — `500` без трассировки стека.
- OpenAPI-спецификация генерируется springdoc из кода: JSON на `/v3/api-docs`, Swagger UI на `/swagger-ui.html`; отдельный статический `openapi.yaml` не вводится.
- Новые зависимости фиксируются версиями: Spring Boot `4.0.10`, springdoc-openapi `3.0.3`; логирование остаётся на log4j2, стандартное логирование Spring Boot исключается.
- Добавляются тесты уровней `unit`, `integration`, `e2e` без моков: успешный расчёт, частичный отчёт, ошибки входа, внутренняя ошибка, OpenAPI и Swagger UI.
- Обновляются README, описание архитектуры, статус и решения проекта.

## Capabilities

### New Capabilities

- `metrics-report-api`: HTTP-контракт расчёта отчёта по CSV, коды ответов, частичный отчёт и совпадение результата с CLI.
- `service-openapi`: публикация OpenAPI-спецификации и Swagger UI, синхронных с реализацией.

### Modified Capabilities

Нет: поведение существующих CLI-сценариев и методики прогона не меняется.

## Impact

`pom.xml`, новые пакеты `src/main/java/by/strimka/web/` и `src/main/resources/application.yml`, общий ввод CSV в `input`, тесты, README, `docs/reference/architecture.md`, `docs/state/status.md`, `docs/state/decisions.md`, при необходимости `.gitlab-ci.yml`. Внешний интерфейс расширяется HTTP-портом, эндпоинтом отчёта и страницей Swagger UI; коды выхода CLI и формат JSON-отчёта остаются прежними.
