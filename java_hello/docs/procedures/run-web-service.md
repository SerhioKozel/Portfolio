# Запуск веб-сервиса

Инструкция по локальному запуску REST-сервиса калькулятора метрик качества и DORA.

## Требования

- JDK 25.
- Maven.
- Свободный порт `9090` (по умолчанию).

## Запуск

Из корня проекта:

```bash
cd /d/fullstackQa/java_hello
mvn -B spring-boot:run
```

Дождитесь строки вида `Tomcat started on port 9090`. Точка входа — `by.strimka.web.WebApplication`.

Остановка — `Ctrl+C` в терминале.

Порт и лимит размера файла заданы в `src/main/resources/application.yml`:

- порт `9090`;
- максимальный размер файла и запроса — 10 МБ.

## Ссылки

После запуска доступны:

- Swagger UI: <http://localhost:9090/swagger-ui.html>
- OpenAPI JSON: <http://localhost:9090/v3/api-docs>
- Эндпоинт расчёта: `POST http://localhost:9090/api/v1/reports`
- Проверка доступности: `GET http://localhost:9090/api/v1/health`

Спецификация OpenAPI генерируется из кода (springdoc); отдельного статического `openapi.yaml` нет.

## Проверка доступности

```bash
curl http://localhost:9090/api/v1/health
```

Ответ — `200` и JSON `{"status":"UP","application":"metrics-calculator"}`. Эндпоинт не требует тела запроса и подходит для проверки, что сервис поднялся.

## Пример запроса

В bash или cmd:

```bash
curl -F "file=@samples/valid/all-metrics-passed.csv;type=text/csv" http://localhost:9090/api/v1/reports
```

В PowerShell вызывайте `curl.exe`, потому что `curl` может быть псевдонимом:

```powershell
curl.exe -F "file=@samples/valid/all-metrics-passed.csv;type=text/csv" http://localhost:9090/api/v1/reports
```

Ответ — JSON с полями `report`, `errors`, `excludedTeams`.

## Коды ответа

- `200` — отчёт полностью или частично рассчитан;
- `400` — ошибка файла или не осталось команд, которые можно оценить;
- `413` — файл больше 10 МБ;
- `500` — внутренняя ошибка без внутренних деталей.

## Другой порт

Не меняя файлы конфигурации:

```bash
mvn -B spring-boot:run -Dspring-boot.run.arguments=--server.port=9091
```

Тогда ссылки будут на `http://localhost:9091/...`.

## Запуск из собранного jar

```bash
mvn -B package
java -jar target/Homework-1.0-SNAPSHOT.jar
```

## Связанные команды

- Полная проверка проекта: `mvn -B clean test`.
- Быстрая проверка структуры и ссылок: `bash scripts/verify.sh --quick`.
- Запуск CLI: см. раздел «Запуск CLI» в `README.md`.
