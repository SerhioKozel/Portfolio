# Архитектура проекта

Базовый пакет: `src/main/java/by/strimka/`.

Слои: `input`, `validation`, `domain`, `metrics` (`quality`, `dora`), `evaluation`, `report`, `output`, `utils`, `exception`, `web`.

## Незыблемые границы

- `Main.main` вызывает `System.exit(App.run(args))`; `App.run` возвращает код выхода и не вызывает `System.exit`.
- Калькуляторы не знают о CSV, консоли и файлах и не хранят состояние между вызовами.
- `evaluation` использует `metrics` и `domain`, но не `output`.
- `App` — единственное место, где собираются CLI-слои. REST-слой собирается отдельно в пакете `web`.
- Отчёт записывается атомарно: сначала временный файл, затем переименование.

## Режимы запуска

- **CLI:** `Main` → `App.run(args)` → чтение файла → `ReportPipeline.process(...)` → `ConsoleRenderer` / `ReportJsonWriter`. Коды выхода 0–4 — контракт.
- **REST:** `WebApplication` (сканирует только `by.strimka.web`) → `ReportController` → `ReportService` → `ReportPipeline.process(...)`. Ответ: `ReportResponse {report, errors, excludedTeams}` или `ProblemDetail`.

Общий путь разбора и расчёта один и тот же: `ReportPipeline` использует `CsvInput.read(InputStream)`, `InputValidator`, `ReportCalculator` (в CLI/REST адаптируется к `TeamEvaluator`) и `ReportMapper`. Ошибки чтения/кодировки классифицируются в `ReportPipeline`. Логика кодов выхода CLI не меняется.

Коды выхода — контракт, таблица в `docs/state/exit-codes.md`. Исторические обоснования — в `docs/state/decisions.md`.
