# Design

## Context

Сейчас приложение — CLI: `Main` вызывает `App.run`, который читает CSV через `CsvReader`, проверяет `InputValidator`, считает `TeamEvaluator` и пишет JSON через `ReportJsonWriter`. Коды выхода 0–4 — контракт (D-10), моки запрещены (D-05), логирование только log4j2 (D-14), Checkstyle строгий (D-19, D-21), покрытие строк не ниже 90 % (D-20). Java 25, Maven, Spring в проекте ещё нет.

Требования — `specs/metrics-report-api/spec.md` и `specs/service-openapi/spec.md`; мотивация — `proposal.md`. Согласованы Spring Boot `4.0.10` (последняя версия линейки 4.0.x) и springdoc-openapi `3.0.3` (собран на Boot 4.0.5).

## Goals / Non-Goals

**Goals:**

- Добавить REST-слой, не меняя CLI, домен, метрики и формат JSON-отчёта.
- Переиспользовать один и тот же разбор, проверку и расчёт для CLI и REST.
- Публиковать OpenAPI и Swagger UI из кода без ручного статического файла.
- Сохранить log4j2, Checkstyle, JaCoCo и теги тестов.

**Non-Goals:**

- Аутентификация, авторизация, CORS и rate limiting.
- База данных, хранение отчётов, история запросов.
- Асинхронная обработка, очереди, пакетные задания.
- Docker, Kubernetes, отдельный фронтенд.
- Изменение CSV-формата, кодов выхода CLI и `docs/source-tasks/`.

## Decisions

### Решение 1: Spring Boot через BOM, а не через parent

В `pom.xml` добавляется импорт `spring-boot-dependencies:4.0.10` в `dependencyManagement` и плагин `spring-boot-maven-plugin:4.0.10` с `mainClass=by.strimka.web.WebApplication`. Parent `spring-boot-starter-parent` не подключается, потому что он меняет управление версиями Surefire, Checkstyle, ресурсов и другие настройки уже работающей сборки. Импорт BOM даёт согласованные версии без побочных изменений. Альтернатива «вручную указать каждую версию» отвергнута: больше точек расхождения. Альтернатива «parent» отвергнута из-за риска регрессии существующих проверок.

### Решение 2: `spring-boot-starter-webmvc`, log4j2 сохраняется

Используется `spring-boot-starter-webmvc`, а не устаревший в Boot 4 `spring-boot-starter-web`. Из `spring-boot-starter-webmvc` и `spring-boot-starter-test` исключается `spring-boot-starter-logging`, чтобы не появилось два binding-а SLF4J. Остаются текущие `log4j-api`, `log4j-core`, `log4j-slf4j2-impl` и `log4j2.xml`. Альтернатива «перейти на Logback» отвергнута: нарушает D-14.

### Решение 3: отдельное приложение в пакете `web`

Добавляется `by.strimka.web.WebApplication` с `@SpringBootApplication(scanBasePackages = "by.strimka.web")`. Сканирование ограничено пакетом `web`, чтобы домен, CLI и утилиты не становились бинами случайно. `Main` и `App` остаются обычными Java-классами без Spring. Внутри `web` выделяются `controller`, `service`, `dto`, `exception`, `config`.

### Решение 4: общий ввод CSV в `input`

BOM и строгий UTF-8 сейчас живут в приватном `App.skipBom` и `Files.newBufferedReader`. Добавляется `by.strimka.input.CsvInput.read(InputStream)`: декодер UTF-8 с `CodingErrorAction.REPORT`, пропуск BOM, затем `CsvReader.read(Reader)`. `App` переводится на `CsvInput`, REST-слой использует его же. Это исключает расхождение «CLI отвергает битую кодировку, а REST молча заменяет символы». Поток закрывает вызывающий код; метод не владеет `InputStream`. Альтернатива «продублировать BOM и декодер в `web`» отвергнута из-за риска разного поведения.

### Решение 5: фасад расчёта и жизненный цикл `TeamEvaluator`

`ReportService` принимает `CsvInput`, `InputValidator` и функциональный интерфейс `ReportCalculator` (`List<QualityEntry> calculate(List<PeriodRecord>)`). Бин `ReportCalculator` ссылается на `TeamEvaluator::evaluateAll`. `TeamEvaluator` — singleton-бин с `destroyMethod="close"`; его пул потокобезопасен, потоки демонические. Это сохраняет многопоточность расчёта и не создаёт пул на каждый запрос. Для теста внутренней ошибки подменяется только бин `ReportCalculator` через `@TestConfiguration`, без моков (D-05).

`ReportService` возвращает неизменяемый результат `Calculation` с полями `report`, `errors`, `excludedTeams`. Ошибка уровня файла или отсутствие оцениваемых команд приводят к `InvalidCsvDataException` со списком `CsvReadError`; непредвиденное исключение калькулятора не перехватывается и уходит в обработчик `500`.

### Решение 6: контракт ответа

Успешный и частичный ответы имеют один формат:

```json
{
  "report": { "entries": [] },
  "errors": [ { "line": 5, "column": "mttr", "message": "..." } ],
  "excludedTeams": ["Broken"]
}
```

`report` — существующий `QualityReport`, поэтому структура и значения совпадают с JSON-отчётом CLI. `errors` и `excludedTeams` добавляются на уровне REST-обёртки и не меняют формат файла CLI. DTO `ReportResponse` и `InputErrorDto` лежат в `web.dto`; доменные `CsvReadError` не отдаются наружу напрямую.

### Решение 7: HTTP-коды и `ProblemDetail`

- `POST /api/v1/reports`, `consumes = multipart/form-data`, обязательная часть `file`.
- `200` — полный или частичный отчёт.
- `400` — ошибка файла, ошибка декодирования, отсутствие части `file`, нет оцениваемых команд.
- `413` — превышение лимита 10 МБ (`MaxUploadSizeExceededException`).
- `500` — непредвиденная ошибка; клиент получает общее описание, подробности пишутся в лог.
- Ответы ошибок — `application/problem+json` на основе `ProblemDetail`; список `errors` добавляется свойством.
- `415` при неверном `Content-Type` остаётся стандартным ответом Spring и отдельно не настраивается.

`@RestControllerAdvice` обрабатывает `InvalidCsvDataException`, `MaxUploadSizeExceededException`, `MissingServletRequestPartException` и `Exception`. Ветка `Exception` логирует ошибку через log4j2 и не возвращает стек и текст исходного исключения.

### Решение 8: OpenAPI из кода

`@OpenAPIDefinition` задаёт `info.title`, `info.version` и `info.description`. Контроллер помечается `@Operation`, `@ApiResponse` и `@Parameter`, DTO — `@Schema`. springdoc публикует JSON на `/v3/api-docs`; Swagger UI включается на `/swagger-ui.html` через `springdoc.swagger-ui.path`. Статический `openapi.yaml` не создаётся. Альтернатива «contract-first со статическим файлом» отвергнута: на текущем этапе она добавляет синхронизацию и проверку расхождений без выгоды.

### Решение 9: конфигурация

`src/main/resources/application.yml` задаёт имя приложения, порт `8080`, `spring.servlet.multipart.max-file-size: 10MB`, `max-request-size: 10MB` и путь Swagger UI. Лимиты вынесены в конфигурацию, чтобы менять их без правки кода. Порт по умолчанию не занят CLI, потому что CLI не поднимает сервер.

### Решение 10: тесты без моков

- `unit`: `CsvInput` (BOM, битый UTF-8, пустой поток), `ReportService` (полный отчёт, частичный, ошибка файла, нет команд, сбой калькулятора через тестовый `ReportCalculator`).
- `integration`: `@SpringBootTest` + MockMvc — `200` для полного и частичного отчёта, `400`, `413`, `500`, JSON `/v3/api-docs`, страница `/swagger-ui.html`. Для `500` — `@TestConfiguration` с падающим `ReportCalculator`.
- `e2e`: `@SpringBootTest(webEnvironment = RANDOM_PORT)` и реальный HTTP-клиент; загрузка `samples/valid/all-metrics-passed.csv`, сверка `report` с JSON-отчётом CLI, два одновременных запроса с разными файлами.
- Все тесты имеют русский `@DisplayName`, теги `unit`/`integration`/`e2e`, таймауты из `TestTimeouts.HANG_GUARD`; `Thread.sleep` не используется.

### Решение 11: документация и состояние

README получает команды запуска REST и пример `curl`, `docs/reference/architecture.md` — слой `web` и границу «CLI и REST используют общий ввод и расчёт». Новое решение фиксируется в `docs/state/decisions.md` (следующий свободный номер D-44), статус — в `docs/state/status.md`. CI уже запускает теги; отдельная джоба не нужна, но проверяется, что новые тесты попадают в `unit`, `integration` и `all-tests`.

## Risks / Trade-offs

- [Spring Boot 4.0.10 и springdoc 3.0.3 собраны на разных патчах 4.0.x] → интеграционный тест `/v3/api-docs` и запуск приложения; при несовместимости остановиться и согласовать смену патча в линейке 4.0.x.
- [Импорт BOM конфликтует с текущим `junit-bom` 6.1.3] → локальный `dependencyManagement` сохраняет приоритет; полный `mvn -B clean test` запускается на раннем шаге.
- [Два SLF4J binding-а из-за стартера логирования] → `spring-boot-starter-logging` исключается; проверяется запуск и отсутствие предупреждений.
- [Новые классы снижают покрытие ниже 90 %] → тесты на все ветки сервиса, обработчика ошибок, конфигурации и DTO; исключения из JaCoCo не добавляются.
- [Строгий Checkstyle валит аннотации и длинные строки] → `mvn --batch-mode validate` на каждом этапе, Javadoc на русском.
- [Multipart держит файл в памяти] → лимит 10 МБ и тест `413`; потоковая обработка внутри лимита.
- [Общий пул `TeamEvaluator` под нагрузкой] → пул потокобезопасен, размер равен числу ядер; e2e проверяет одновременные запросы.
- [Рефакторинг `App` на `CsvInput` меняет CLI] → существующие e2e-тесты кодов выхода и BOM остаются обязательными.

## Migration Plan

Изменение обратно совместимо: CLI продолжает работать, REST добавляется рядом. Порядок: зависимости и BOM → `WebApplication` и конфигурация → общий `CsvInput` и рефакторинг `App` → `ReportService` → контроллер и обработчик ошибок → OpenAPI → тесты → документация и состояние → полная проверка → прогон сценариев владельцем. Откат: удалить пакет `web`, зависимости Spring и `application.yml`; домен и CLI при этом не затронуты.

## Open Questions

Нет.
