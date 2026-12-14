# Запуск веб-сервиса

Инструкция по локальному запуску веб-сервиса калькулятора метрик качества и DORA.

## Требования

- JDK 25.
- Maven.
- Docker (рекомендуется) или локальный PostgreSQL 18; параметры подключения — в переменных окружения.
- Свободный порт `9090` (по умолчанию); для ручного запуска без Docker нужен ещё `5432`.
- Для браузерных тестов — Chromium, установленный Playwright (см. раздел «Браузерные тесты»).

## Docker Compose

Самый короткий путь: приложение и PostgreSQL поднимаются одной командой.

1. Скопируйте `.env.example` в `.env` и задайте пароль в `POSTGRES_PASSWORD` и `SPRING_DATASOURCE_PASSWORD` (значения должны совпадать).
2. Соберите и запустите:

```bash
docker compose up -d --build
```

3. Дождитесь healthy-статуса базы и старта приложения, затем откройте <http://localhost:9090/api/v1/health>.

Что важно знать:

- Приложение работает в профиле `prod`; данные PostgreSQL лежат в томе `pgdata`.
- Порт на хосте задаётся `APP_PORT` (по умолчанию `9090`). Если порт занят: `APP_PORT=9091 docker compose up -d`.
- Для локального HTTP в `.env` установлено `SESSION_COOKIE_SECURE=false`; иначе браузер не отправит `Secure`-cookie. За HTTPS-прокси установите `true`.
- Без `SPRING_DATASOURCE_PASSWORD` compose завершается ошибкой; пароль `metrics/metrics` по умолчанию не подставляется.

Остановка и данные:

```bash
docker compose stop                 # остановить, том сохраняется
docker compose restart              # перезапустить, данные на месте
docker compose down                 # удалить контейнеры, том сохраняется
docker compose down -v              # удалить контейнеры и данные (необратимо)
```

Логи: `docker compose logs -f app`. Smoke-проверка: `bash scripts/docker-smoke.sh --up` (сборка, проверки и очистка) или `bash scripts/docker-smoke.sh` для уже запущенного стенда.

## PostgreSQL

Приложение не стартует без базы: при запуске Flyway применяет миграции из `src/main/resources/db/migration`, а тесты поднимают базу сами через Testcontainers, поэтому для ручного запуска её нужно подготовить один раз.

### Короткий чек-лист

1. Docker запущен, порт `5432` свободен.
2. Контейнер `metrics-postgres` создан (первый запуск) или запущен (`docker start`).
3. `pg_isready` отвечает `accepting connections`.
4. `mvn -B spring-boot:run` пишет `Tomcat started on port 9090`.
5. `GET /api/v1/health` возвращает `200`.
6. Открыта страница <http://localhost:9090/register>.

### Первый запуск в Docker

Из корня проекта:

```bash
docker run -d --name metrics-postgres -p 5432:5432 \
  -e POSTGRES_DB=metrics -e POSTGRES_USER=metrics -e POSTGRES_PASSWORD=metrics \
  postgres:18.7-alpine
```

Параметры совпадают с умолчаниями профиля `dev` (`src/main/resources/application-dev.yml`):

- база — `metrics`;
- пользователь и пароль — `metrics`;
- адрес — `jdbc:postgresql://localhost:5432/metrics`.

Проверьте готовность базы (должно быть `accepting connections`):

```bash
docker exec metrics-postgres pg_isready -U metrics -d metrics
```

### Повседневные команды

```bash
docker start metrics-postgres   # запустить остановленную базу
docker stop metrics-postgres    # остановить, данные сохраняются
docker ps --filter name=metrics-postgres
```

Удаление базы вместе с данными (необратимо):

```bash
docker rm -f metrics-postgres
```

### Локальный PostgreSQL вместо Docker

Если PostgreSQL 18 установлен как служба, создайте базу и пользователя `metrics` с паролем `metrics` и передайте параметры подключения:

```bash
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/metrics \
SPRING_DATASOURCE_USERNAME=metrics \
SPRING_DATASOURCE_PASSWORD=metrics \
mvn -B spring-boot:run
```

## Запуск

Порядок: поднять базу (см. «PostgreSQL»), затем из корня проекта:

```bash
cd /d/fullstackQa/java_hello
mvn -B spring-boot:run
```

Без активного профиля используется `dev`. Дождитесь строки вида `Tomcat started on port 9090`. Точка входа — `by.strimka.web.WebApplication`. После старта проверьте доступность по адресу <http://localhost:9090/api/v1/health> (см. «Проверка доступности»).

Остановка — `Ctrl+C` в терминале; база при этом продолжает работать.

### Профили `dev` и `prod`

- `dev` активен по умолчанию: локальные `metrics/metrics`, cookie сессии без `Secure`, запуск по HTTP.
- `prod` требует явных `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` и `SPRING_DATASOURCE_PASSWORD`; значений по умолчанию нет, поэтому без пароля приложение не стартует. Cookie сессии получает `Secure`, `HttpOnly` и `SameSite=Lax`. В Docker Compose профиль `prod` включён, а `SERVER_SERVLET_SESSION_COOKIE_SECURE` берётся из `SESSION_COOKIE_SECURE`.

Рабочий запуск без Docker:

```bash
SPRING_PROFILES_ACTIVE=prod \
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/metrics \
SPRING_DATASOURCE_USERNAME=metrics \
SPRING_DATASOURCE_PASSWORD='<пароль>' \
mvn -B spring-boot:run
```

`POST /login` и `POST /register` ограничены по частоте: по умолчанию 10 попыток входа в минуту и 5 попыток регистрации за 10 минут с одного адреса. При превышении возвращается `429` с `Retry-After`; лимиты меняются в `application.yml`. Счётчик живёт в памяти процесса, поэтому после перезапуска сбрасывается, а за обратным прокси все клиенты могут делить адрес прокси.

### Если база не запущена

Старт падает с `Failed to obtain JDBC Connection`, а в причине — `Connection to localhost:5432 refused` или `PSQLException`. Это значит, что PostgreSQL не слушает порт. Что сделать:

1. Запустите контейнер: `docker start metrics-postgres`.
2. Если контейнера ещё нет, выполните команду из раздела «Первый запуск в Docker».
3. Проверьте готовность: `docker exec metrics-postgres pg_isready -U metrics -d metrics`.
4. Если порт `5432` занят другой базой, задайте другой порт и адрес через `SPRING_DATASOURCE_URL`.

Порт и лимит размера файла заданы в `src/main/resources/application.yml`:

- порт `9090`;
- максимальный размер файла и запроса — 10 МБ;
- подключение к PostgreSQL: `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`; в профиле `dev` есть локальные значения по умолчанию, в `prod` — нет;
- сессия — 30 минут, cookie `HttpOnly` и `SameSite=Lax`, в профиле `prod` дополнительно `Secure`;
- лимиты входа и регистрации — `app.security.rate-limit.*` в `application.yml`.

Миграции из `src/main/resources/db/migration` применяет Flyway при каждом старте; уже применённые файлы не редактируются, изменения схемы добавляются новым файлом `V2__...`. Параметры подключения можно задать без правки файлов:

```bash
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/metrics \
SPRING_DATASOURCE_USERNAME=metrics \
SPRING_DATASOURCE_PASSWORD=metrics \
mvn -B spring-boot:run
```

## Веб-интерфейс

1. Откройте <http://localhost:9090/register>.
2. Задайте имя (3–32 символа, латиница, цифры, `.`, `_`, `-`) и пароль (не короче 8 символов и не длиннее 72 байт UTF-8). Email необязателен и не подтверждается.
3. После регистрации войдите на <http://localhost:9090/login>.
4. В кабинете <http://localhost:9090/app> выберите CSV и нажмите «Рассчитать».
5. Выход — кнопка «Выйти» в кабинете.

Загруженные команды и периоды сохраняются в PostgreSQL по ключу «команда + год + месяц»; повторная загрузка обновляет метрики. Просмотр и правка доступны через CRUD API (см. `README.md`).

## Ссылки

После запуска доступны:

- Страница входа: <http://localhost:9090/login>
- Регистрация: <http://localhost:9090/register>
- Кабинет: <http://localhost:9090/app>
- Swagger UI: <http://localhost:9090/swagger-ui.html>
- OpenAPI JSON: <http://localhost:9090/v3/api-docs>
- Эндпоинт расчёта: `POST http://localhost:9090/api/v1/reports` (требует входа и CSRF)
- Команды: `GET/POST http://localhost:9090/api/v1/teams` (требует входа; изменение — с CSRF)
- Периоды: `GET/POST http://localhost:9090/api/v1/teams/{id}/periods`
- Проверка доступности: `GET http://localhost:9090/api/v1/health`

Спецификация OpenAPI генерируется из кода (springdoc); отдельного статического `openapi.yaml` нет.

## Проверка доступности

```bash
curl http://localhost:9090/api/v1/health
```

Ответ — `200` и JSON `{"status":"UP","application":"metrics-calculator"}`. Эндпоинт не требует тела запроса и подходит для проверки, что сервис поднялся.

## Пример запроса к API

API использует сессию и CSRF, поэтому сначала войдите по форме и сохраните cookie. В bash:

```bash
BASE=http://localhost:9090
USER=student
PASS=password1
CSV=samples/valid/all-metrics-passed.csv

TOKEN=$(curl -s -c cookies.txt "$BASE/login" | grep -o 'name="_csrf" value="[^"]*"' | head -1 | sed 's/.*value="//;s/"//')
curl -s -b cookies.txt -c cookies.txt -X POST "$BASE/login" \
  -d "username=$USER&password=$PASS&_csrf=$TOKEN" -o /dev/null
TOKEN=$(curl -s -b cookies.txt -c cookies.txt "$BASE/app" | grep -o 'name="_csrf" value="[^"]*"' | head -1 | sed 's/.*value="//;s/"//')
curl -s -b cookies.txt -F "file=@$CSV;type=text/csv" -F "_csrf=$TOKEN" "$BASE/api/v1/reports"
```

В PowerShell вызывайте `curl.exe`, потому что `curl` может быть псевдонимом. Файл `cookies.txt` создаётся во временном каталоге и не коммитится.

Ответ — JSON с полями `report`, `errors`, `excludedTeams`.

## Коды ответа

- `200` — отчёт полностью или частично рассчитан;
- `400` — ошибка файла или не осталось команд, которые можно оценить;
- `401` — запрос к API без входа;
- `403` — нет CSRF-токена;
- `413` — файл больше 10 МБ;
- `500` — внутренняя ошибка без внутренних деталей.

## Браузерные тесты

Сквозные сценарии интерфейса выполняет Playwright Java. Один раз установите Chromium:

```bash
mvn -B exec:java -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.classpathScope=test -Dexec.args="install chromium"
```

Запуск только браузерных тестов:

```bash
mvn -B test -Dtest=WebUiE2eTest -Djacoco.skip=true
```

Тест сам пропускает автоматическую загрузку браузеров Playwright: без установленного Chromium он сразу сообщает, что исполняемый файл не найден. Каталог `~/.cache/ms-playwright` (в Windows — `%LOCALAPPDATA%\ms-playwright`) можно кэшировать в CI; артефакты `test-results/` и `playwright-report/` не коммитятся.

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
