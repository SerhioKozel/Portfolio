# Архитектура проекта

Базовый пакет: `src/main/java/by/strimka/`.

Слои: `input`, `validation`, `domain`, `metrics` (`quality`, `dora`), `evaluation`, `report`, `output`, `utils`, `exception`, `web`, `storage`.

## Незыблемые границы

- `Main.main` вызывает `System.exit(App.run(args))`; `App.run` возвращает код выхода и не вызывает `System.exit`.
- Калькуляторы не знают о CSV, консоли и файлах и не хранят состояние между вызовами.
- `evaluation` использует `metrics` и `domain`, но не `output`.
- `App` — единственное место, где собираются CLI-слои. REST-слой собирается отдельно в пакете `web`.
- Отчёт записывается атомарно: сначала временный файл, затем переименование.

## Режимы запуска

- **CLI:** `Main` → `App.run(args)` → чтение файла → `ReportPipeline.process(...)` → `ConsoleRenderer` / `ReportJsonWriter`. Коды выхода 0–4 — контракт.
- **REST:** `WebApplication` (сканирует `by.strimka.web` и `by.strimka.storage`) → `ReportController` → `ReportImportService` → `ReportService` → `ReportPipeline.process(...)`, затем upsert команд и периодов. Ответ: `ReportResponse {report, errors, excludedTeams}` или `ProblemDetail`.
- **CRUD API:** `TeamController` (`/api/v1/teams`) и `TeamPeriodController` (`/api/v1/teams/{id}/periods`) → `TeamService` → `MetricRequestValidator` и репозитории `TeamRepository` / `MetricPeriodRepository`. Ошибки проверки, отсутствия и конфликта переводятся в `ProblemDetail` с кодами `400/404/409`.
- **API-токены:** `ApiTokenController` (`/api/v1/tokens`) и `TokenPageController` (`/app/tokens`) → `ApiTokenService` → `ApiTokenGenerator` и `ApiTokenRepository`. Исходное значение выпускается один раз, в базе остаются SHA-256-хеш и префикс.
- **Веб-интерфейс:** те же `WebApplication` и `ReportImportService`, но страницы Thymeleaf: `LoginController` (`/login`), `RegistrationController` (`/register`), `PageController` (`/app`, `POST /app/reports`), `TeamPageController` (`/app/teams/{id}`), `TokenPageController` (`/app/tokens`). Пользователи, команды, периоды и токены хранятся в PostgreSQL (`storage`).

Общий путь разбора и расчёта один и тот же: `ReportPipeline` использует `CsvInput.read(InputStream)`, `InputValidator`, `ReportCalculator` (в CLI/REST адаптируется к `TeamEvaluator`) и `ReportMapper`. Ошибки чтения/кодировки классифицируются в `ReportPipeline`. Логика кодов выхода CLI не меняется.

- **Дашборд:** `DashboardService` загружает команды и периоды, превращает их в `PeriodRecord` и считает тем же `ReportCalculator`, что CLI и REST. `DashboardView` строит KPI (число команд, средний балл, вердикты), динамику по месяцам, распределение уровней и строки списка команд; команда без периодов остаётся в списке с пометкой «нет данных». `TeamPageView` отдаёт месяцы команды для графиков и точной таблицы. Главная страница не содержит таблицы метрик: детализация доступна только на `/app/teams/{id}`, неизвестный идентификатор даёт `404` и `error.html`.

## Хранилище

- Единственная база — PostgreSQL; параметры подключения задаются через `spring.datasource.*` (`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`), пул — HikariCP.
- Схема управляется Flyway: `src/main/resources/db/migration/V1__init.sql` применяется при старте и создаёт таблицы `users`, `teams`, `metric_periods`, `api_tokens`. `spring.flyway.baseline-on-migrate=true` с версией 1 фиксирует V1 на базах, созданных прежним `schema.sql`. Изменения схемы добавляются только новыми файлами `V2__*.sql`.
- `UserRepository` ищет имя через `LOWER(username)` и уникальный индекс `users_username_lower_idx`; `TeamRepository` и `MetricPeriodRepository` работают через `JdbcTemplate`, период уникален в пределах команды, удаление команды каскадно удаляет периоды. Для CRUD API период вставляется и заменяется отдельными операциями (`insert`, `update`), а не upsert: повторное создание периода даёт `409`.
- `ApiTokenRepository` хранит в `api_tokens` только хеш `token_hash` (уникальный) и префикс `token_prefix`; имя уникально в пределах владельца, `expires_at` обязателен, `revoked_at` и `last_used_at` необязательны, удаление пользователя каскадно удаляет токены. Активным считается токен без отзыва с неистёкшим сроком; `last_used_at` обновляется не чаще раза в минуту.
- `MetricLimits` хранит общие границы (месяц, год, максимальное значение, длины названия и назначения), поэтому `InputValidator` для CSV и `MetricRequestValidator` для REST проверяют одно и то же.
- `ReportImportService` в одной транзакции сохраняет принятые записи: команда обновляется по названию, период — по ключу «команда + год + месяц». Отклонённый файл и команда с ошибкой в базу не попадают.
- Интеграционные тесты поднимают один контейнер `postgres:18.7-alpine` на тестовую JVM (`PostgresTestSupport`), схему применяет Flyway при старте контекста; данные тестов уникальны по именам.

## Сборка фронтенда

- `frontend/` — TypeScript-модули и Vite; `frontend-maven-plugin` ставит Node 26.15.0 и npm 11.21.3 в `target/node`, выполняет `npm ci` и `npm run build` в фазе `generate-resources`.
- Сборка кладёт `main.js` и ленивые чанки `dashboard.js`, `team.js`, `mount.js` (ECharts) в `target/classes/static/dist`; шаблоны подключают `/dist/main.js` через общий фрагмент `fragments/head-theme.html`.
- `theme.ts` ставит тему до отрисовки, хранит выбор в `localStorage`, учитывает `prefers-color-scheme` и шлёт событие `metrics:themechange`; `dashboard.ts` и `team.ts` читают JSON из `<script type="application/json">` и через динамический `import()` грузят только свои графики. `charts/echarts.ts` регистрирует модульные Line/Bar/Pie/Radar и CanvasRenderer, `charts/mount.ts` перерисовывает график при смене темы и выставляет `data-chart-state`/`data-chart-theme`.

## Docker и CI

- `Dockerfile` — два этапа. Сборка на `maven:3.9-eclipse-temurin-25`: копируются `pom.xml`, `config/`, `frontend/` и `src/`, затем `mvn -B -DskipTests package` собирает фронтенд и исполняемый jar; Maven и npm используют BuildKit-кэш. Запуск на `eclipse-temurin:25-jre-noble` от пользователя `app`; в образ попадают только JRE и `app.jar`, каталог `/app/logs` доступен на запись. Maven, Node и исходники в runtime-образ не входят.
- `docker-compose.yml` поднимает `app` и `db` (`postgres:18.7-alpine`). База хранит данные в томе `pgdata`, смонтированном на `/var/lib/postgresql` (в PostgreSQL 18 `PGDATA` — `/var/lib/postgresql/18/docker`), и имеет healthcheck; `app` стартует только после `service_healthy`. Переменные читаются из `.env`: `SPRING_PROFILES_ACTIVE=prod`, `SPRING_DATASOURCE_*`, `POSTGRES_*`. Пароль обязателен, `APP_PORT` задаёт порт на хосте. `SESSION_COOKIE_SECURE=false` переопределяет `Secure`-cookie для локального HTTP.
- `scripts/docker-smoke.sh` проверяет здоровье, `/login`, `401` на `POST /api/v1/reports` без входа, регистрацию и вход, выпуск API-токена, `200` на `GET /api/v1/teams` с Bearer и `401` без него. С `--up` скрипт сам собирает и поднимает стенд, а затем удаляет контейнеры и том; при падении сохраняет логи в `target/docker-smoke/`.
- В `.gitlab-ci.yml` джоба `docker-compose-smoke` (MR и ветка по умолчанию) запускает тот же сценарий на Docker-in-Docker. Стенд проверяется по `BASE_URL=http://docker:9090`: порт публикуется на демоне сервиса `docker`, поэтому `localhost` контейнера джобы не подходит. Кэш Maven и frontend-сборки — `.m2/repository/`, `.npm/`, `frontend/node/`, `target/node/` с ключом по `pom.xml` и `frontend/package-lock.json`; `NPM_CONFIG_CACHE` указывает npm в проектный `.npm`, потому что GitLab не кэширует `~/.npm`. Новых зависимостей приложения нет.

## Веб-слой и доступ

- `SecurityConfig`: form login на `/login`, выход `POST /logout`, сессия 30 минут, cookie `HttpOnly` и `SameSite=Lax`, CSRF включён. Для `/api/v1/tokens/**` объявлена отдельная цепочка `@Order(1)`: только сессия и CSRF, Bearer здесь не принимается.
- `ApiTokenAuthenticationFilter` подключён перед `CsrfFilter` основной цепочки: валидный `Authorization: Bearer` аутентифицирует запрос к `/api/**` от имени владельца и помечает запрос атрибутом, по которому CSRF пропускается; недействительный, истёкший или отозванный токен сразу даёт `401 ProblemDetail` с `WWW-Authenticate: Bearer` и не откатывается к сессии.
- Без входа открыты `/login`, `/register`, `/css/**`, `/dist/**`, `/error`, `/api/v1/health`, `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html`. Остальные пути, включая `POST /api/v1/reports` и `/app`, требуют аутентификации сессией или Bearer-токеном (кроме управления токенами).
- `PathAwareAuthenticationEntryPoint` и `PathAwareAccessDeniedHandler` выбирают ответ по пути: `/api/**` получает `401`/`403` в формате `ProblemDetail`, страницы — редирект на вход или стандартную ошибку.
- Ошибки страниц обрабатывают `PageExceptionHandler` и `UploadSizeExceptionHandler`; ошибки REST — `ApiExceptionHandler` и `StandardErrorAdvice`.
- Загрузка CSV через форму: полный успех — `POST/Redirect/GET` на `/app` с flash-сообщением, частичный импорт показывает ошибки и исключённые команды на дашборде, отклонённый файл — `400` без записи в базу. Неизвестная команда на `/app/teams/{id}` даёт `404` с шаблоном `error.html`.
- `OpenApiConfig` добавляет схемы `sessionAuth` (cookie сессии) и `bearerAuth` (заголовок `Authorization: Bearer`), которые используют операции CRUD API и управления токенами.
- Пользователи: таблица `users` в PostgreSQL, пароли — BCrypt, поиск имени регистронезависимый. Email необязателен и не подтверждается.

Коды выхода — контракт, таблица в `docs/state/exit-codes.md`. Исторические обоснования — в `docs/state/decisions.md`.
