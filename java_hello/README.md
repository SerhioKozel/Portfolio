# Калькулятор метрик: качество и DORA

Приложение читает CSV с данными команд по месяцам, считает восемь метрик — четыре метрики качества и четыре метрики DORA, определяет уровень каждой метрики и итоговую оценку команды, выводит отчёт в консоль и записывает JSON рядом с входным файлом.

## Требования

- Java 25 и Maven. Версии зависимостей и настроек сборки — в `pom.xml`.
- Дополнительные программы для запуска не нужны.

## Сборка и проверки

Полная проверка: Checkstyle, все тесты и покрытие строк не ниже 90%.

```bash
mvn -B clean test
```

Проверка структуры, ссылок и кодов выхода без полного прогона:

```bash
bash scripts/verify.sh --quick
```

Проверка связности адаптера OpenCode с переносимым ядром правил:

```bash
bash scripts/verify-opencode.sh
```

Прогон одной группы тестов: `mvn -B test -Dgroups=unit|integration|e2e -Djacoco.skip=true`.

## Мутационное тестирование

PIT запускается только по требованию через профиль `mutation`; обычная сборка его не использует.

```bash
mvn -B -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage
```

Охват: `metrics`, `evaluation`, `validation`, `input`, `utils`; в прогон входят только unit-тесты.
Отчёт: `target/pit-reports/index.html`. Итоги, разбор выживших и ограничения —
[docs/verification/mutation-testing.md](docs/verification/mutation-testing.md).
Порог mutation score задан в профиле: `mutationThreshold = 90`, `testStrengthThreshold = 95` (D-45 в `docs/state/decisions.md`).

## Запуск CLI

Приложение принимает ровно один аргумент — путь к CSV-файлу:

```bash
mvn -B compile exec:java -Dexec.mainClass=by.strimka.Main -Dexec.args="samples/valid/all-metrics-passed.csv"
```

Точка входа — `by.strimka.Main`; она передаёт код возврата из `App.run` в `System.exit`. Отчёт записывается рядом со входным файлом под именем `<имя-входа>-report.json` и создаётся атомарно: сначала временный файл, затем переименование.

Готовые примеры и ожидаемый вывод лежат в `samples/valid/`, `samples/partial/` и `samples/invalid/` — в каждом каталоге есть файл `EXPECTED.md`.

## Запуск REST-сервиса

Подробная инструкция: [docs/procedures/run-web-service.md](docs/procedures/run-web-service.md).

Запуск веб-приложения:

```bash
mvn -B spring-boot:run
```

Сервис по умолчанию слушает порт `9090`. Лимит размера загружаемого CSV — 10 МБ.

### Пример запроса

```bash
curl -F "file=@samples/valid/all-metrics-passed.csv;type=text/csv" http://localhost:9090/api/v1/reports
```

Ответ содержит поля `report`, `errors` и `excludedTeams`. При ошибке файла или отсутствии оцениваемых команд возвращается `400` с `application/problem+json` и списком `errors`; при превышении лимита — `413`; при внутренней ошибке — `500` без внутренних деталей.

Проверка доступности: `GET http://localhost:9090/api/v1/health` возвращает `{"status":"UP","application":"metrics-calculator"}`.

### OpenAPI и Swagger UI

- Спецификация OpenAPI: `http://localhost:9090/v3/api-docs`
- Swagger UI: `http://localhost:9090/swagger-ui.html`

Спецификация генерируется из кода (springdoc), статический `openapi.yaml` не используется.

## Входные данные

- Кодировка UTF-8; разделитель полей — `;`, десятичная точка в числах.
- Поля заголовка: `month;year;teamName;purpose;criticality;prodBugs;closedTasks;testBugs;testingTime;leadTime;changesLeadTime;releases;failures;mttr`.
- Ошибки разбора и валидации собираются в один список и выводятся за один запуск. Если ошибка относится к файлу или не осталось ни одной команды, которую можно оценить, отчёт не создаётся.

## Коды выхода

| Код | Значение |
| --- | --- |
| 0 | Успех: все команды выполнили уровень |
| 1 | Неверные входные данные |
| 2 | Отчёт создан, но есть команды вне уровня |
| 3 | Ошибка записи отчёта |
| 4 | Внутренняя ошибка расчёта |

Коды 0–4 — контракт; изменение возможно только по согласованию. Подробности: `docs/state/exit-codes.md`.

## Структура

| Каталог | Назначение |
| --- | --- |
| `src/main/java/by/strimka/` | Исходный код: ввод, проверка, домен, метрики, оценка, отчёт, вывод, веб-слой, логирование |
| `src/test/java/` | Тесты с тегами `unit`, `integration`, `e2e` |
| `config/checkstyle.xml` | Правила стиля |
| `samples/` | Примеры входных файлов и ожидаемый вывод |
| `docs/source-tasks/` | Исходные тексты заданий, только для чтения |
| `specs/` | Шаблон спецификации |
| `scenarios/` | Ручные сценарии и журнал метрик |
| `docs/procedures/`, `docs/reference/`, `docs/state/`, `docs/verification/` | Переносимое ядро правил, процедуры и статус |
| `scripts/` | Проверки и подготовка прогона сценариев |
| `.opencode/` | Тонкий адаптер OpenCode: права, триггеры и ссылки на процедуры |

## Правила работы

Правила лежат в переносимом ядре: `AGENTS.md`, `docs/reference/conventions.md`, `docs/procedures/`, `docs/state/decisions.md`. Адаптер не дублирует их текст и содержит только ссылки, триггеры и права; права связаны с процедурами идентификаторами `P-...`.

После изменения правил, модели или адаптера владелец прогоняет сценарии по `docs/procedures/scenario-run.md`; результат записывается в `scenarios/log.md`. Стоп-правило: две неудачные попытки — остановиться и спросить человека.

## Статус

Текущее состояние проекта и открытые вопросы — `docs/state/status.md`. Открытых вопросов нет; D-29 закрыт.
