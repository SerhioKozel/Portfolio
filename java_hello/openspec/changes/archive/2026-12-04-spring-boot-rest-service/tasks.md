# Tasks

## 1. Зависимости и каркас приложения

- [x] 1.1 Добавить в `pom.xml` импорт `spring-boot-dependencies:4.0.10`, `spring-boot-starter-webmvc`, `springdoc-openapi-starter-webmvc-ui:3.0.3`, `spring-boot-starter-test` и `spring-boot-maven-plugin:4.0.10`; исключить `spring-boot-starter-logging` из веб- и тестового стартеров; проверить `mvn --batch-mode validate` и `mvn --batch-mode dependency:tree`, что Logback и второй SLF4J binding не появились.
- [x] 1.2 Создать `by.strimka.web.WebApplication` со сканированием только пакета `web` и `src/main/resources/application.yml` с портом `8080`, лимитами multipart 10 МБ и путём Swagger UI; проверить запуск `mvn --batch-mode spring-boot:run` и ответ `200` на `/v3/api-docs`.
- [x] 1.3 Убедиться, что CLI не затронут: выполнить `mvn --batch-mode test -Dgroups=e2e -Djacoco.skip=true` и проверить зелёные `AppTest` и `SampleRunTest` с прежними кодами выхода.

## 2. Общий ввод CSV

- [x] 2.1 Добавить `by.strimka.input.CsvInput.read(InputStream)` со строгим декодером UTF-8 (`CodingErrorAction.REPORT`) и пропуском BOM; перевести `App` на него без изменения кодов выхода; проверить существующими тестами `AppTest` на BOM, битую кодировку и пустой файл.
- [x] 2.2 Добавить unit-тесты `CsvInput` на BOM, битый UTF-8, пустой поток и корректный CSV; проверить `mvn --batch-mode test -Dgroups=unit -Djacoco.skip=true` и покрытие новых ветвей.

## 3. Сервис расчёта

- [x] 3.1 Реализовать `ReportService`, `ReportCalculator`, результат `Calculation` и `InvalidCsvDataException`; проверить unit-тестами полный отчёт, частичный отчёт, ошибку файла, отсутствие оцениваемых команд и сбой калькулятора через тестовый `ReportCalculator` без моков.
- [x] 3.2 Добавить бины `TeamEvaluator` (`destroyMethod="close"`) и `ReportCalculator` в конфигурации `web`; проверить интеграционным тестом загрузки контекста, что сервис возвращает отчёт по `samples/valid/all-metrics-passed.csv`.
- [x] 3.3 Проверить Javadoc на русском и стиль новых классов через `mvn --batch-mode validate`; устранить нарушения Checkstyle.

## 4. REST-контроллер и ошибки

- [x] 4.1 Добавить DTO `ReportResponse` и `InputErrorDto` и контроллер `POST /api/v1/reports` с обязательной multipart-частью `file`; проверить интеграционными тестами `200` для полного и частичного отчёта и совпадение полей `report`, `errors`, `excludedTeams`.
- [x] 4.2 Добавить `@RestControllerAdvice` с `ProblemDetail` для `400`, `413` и `500`; проверить тестами статус, `application/problem+json`, наличие `errors` у `400` и отсутствие трассировки и внутреннего текста у `500`.
- [x] 4.3 Настроить логирование внутренней ошибки через log4j2; проверить тестом, что ответ `500` общий, а подробности попадают в лог.

## 5. OpenAPI и Swagger UI

- [x] 5.1 Добавить `@OpenAPIDefinition` с названием, версией и описанием, аннотации `@Operation`, `@ApiResponse`, `@Parameter` и `@Schema`; проверить интеграционным тестом `/v3/api-docs`: путь `/api/v1/reports`, метод `post`, multipart-часть `file`, ответы `400`, `413`, `500` и непустой `info`.
- [x] 5.2 Проверить интеграционным тестом доступность `/swagger-ui.html` без авторизации и загрузку спецификации; убедиться, что статический `openapi.yaml` не создаётся.

## 6. Сквозные проверки

- [x] 6.1 Добавить e2e-тест с `RANDOM_PORT` и реальным HTTP-клиентом: загрузить `samples/valid/all-metrics-passed.csv` и сверить `report` с JSON-отчётом CLI; проверить `mvn --batch-mode test -Dgroups=e2e -Djacoco.skip=true`.
- [x] 6.2 Добавить e2e-тест двух одновременных запросов с разными CSV; проверить, что каждый ответ содержит только свою команду и запросы не разделяют состояние.

## 7. Документация и состояние

- [x] 7.1 Обновить README: запуск REST, пример `curl` с multipart, пути Swagger UI и `/v3/api-docs`, лимит 10 МБ; проверить команды вручную на запущенном сервисе.
- [x] 7.2 Обновить `docs/reference/architecture.md` (слой `web`, общий ввод и расчёт), `docs/state/decisions.md` (D-44 о Spring Boot и OpenAPI) и `docs/state/status.md`; проверить ссылки и отсутствие противоречий с D-10, D-14 и D-05.
- [x] 7.3 Проверить `.gitlab-ci.yml`: новые тесты попадают в `unit-tests`, `integration-tests` и `all-tests`; при необходимости обновить джобы и проверить синтаксис конфигурации.

## 8. Итоговая проверка

- [x] 8.1 Выполнить `mvn -B clean test`: все тесты зелёные, Checkstyle без нарушений, покрытие строк не ниже 90 %.
- [x] 8.2 Запустить сервис и вручную проверить сценарии: полный отчёт, частичный отчёт, `400`, `413`, `500`, Swagger UI; зафиксировать команды и результаты.
- [x] 8.3 Передать владельцу прогон сценариев по `docs/procedures/scenario-run.md` и записать результат в `scenarios/log.md`.

## Workflow follow-up

- Заархивировать изменение после ревью и зелёной полной проверки.
- Проверить результат после архивации и обновить статус проекта.
