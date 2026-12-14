# Статус проекта и план работ

Снимок на 14.12.2026. Обновляется по мере выполнения шагов.

## Ветки и MR

- **main:** содержит ДЗ 08.09, 17.09, 01.10, 09.10 и 10-29 (смержены).
- **HW-2026-12-03:** базовая ветка (REST-сервис, D-44; мутационное тестирование, D-45; health/порт 9090, D-46/D-47). Коммиты `6e36109`, `4c01c3d`, `1b1ed1f`, `5a7b84b`, `8bd2324` на месте.
- **HW-2026-12-03-1:** рабочая ветка для `add-fullstack-metrics-dashboard`, отрезана от `origin/HW-2026-12-03`. Группы 1–7 закоммичены (`6a4a73a`, `33fac20`, `d80d5f0`, `aa192c4`, `9677923`, `699f707`, `ecb11ed`), UI — `e611dfb`, фикс CI — `f776bf1`, Docker и smoke — `c9b3048`, Docker-in-Docker — `b06ecec`, формат коммитов и PIT — `4159afd`, Flyway — `49b197c`, сценарии и задачи — `6448fc5`, архив OpenSpec — `b2bbb9c`, мутационный CI — `7f2389e`. Пайплайны #3191578895, #3192064685 и #3192584124 зелёные, включая `playwright-e2e`, `docker-compose-smoke` и `mutation-tests`.
- **HW-2026-11-23:** коммиты `9fbca89` и `8f636ce` запушены. Открыт MR, ожидает ревью; слияние не выполнялось.
- **HW-2026-10-29:** ветка удалена после слияния в `main`; рабочая ветка `-agent` больше не используется.

## Что уже есть в проекте

| Область | Статус | Где |
|--------|--------|-----|
| Восемь метрик качества и DORA | есть | `src/main/java/by/strimka/metrics/` |
| CSV-ввод | есть | `src/main/java/by/strimka/input/` |
| Модель качества и отчёт | есть | `evaluation/`, `report/` |
| Многопоточность | есть | `TeamEvaluator` (ExecutorService), тесты `TeamEvaluatorConcurrencyTest`, `TeamEvaluatorLifecycleTest` |
| Графики JFreeChart | есть | `QualityChartRenderer`, `DatasetAndChartsTest` |
| Allure (Java) | есть, версия 3.0.1 | `pom.xml`, `DatasetAndChartsTest`. Сборка подтверждена пользователем |
| Checkstyle | есть, строгий режим, `UnusedImports` | `config/checkstyle.xml`, `pom.xml`. 0 нарушений в сборке |
| JaCoCo | есть, порог 90% | `pom.xml`. Строки 95%, ветви 86%, замер 11.12.2026; D-28 |
| log4j | есть | `src/main/resources/log4j2.xml` |
| CI: SAST, Secret Detection | есть, в MR и branch-пайплайнах | `.gitlab-ci.yml`, D-38 |
| CI: unit и integration в ветке, e2e при слиянии | есть | `.gitlab-ci.yml`: `unit-tests`, `integration-tests`, `all-tests` |
| CI: браузерные e2e Playwright | есть, отдельная джоба `playwright-e2e` | `.gitlab-ci.yml`, D-54 |
| CI: полный прогон и артефакты | есть | джоба `all-tests` |
| CI: отчёт Allure и GitLab Pages | есть | джобы `allure-report`, `pages` (CLI allure 3.33.0) |
| Mockito | не используется | решено, D-05 |
| Фабрика метрик | удалена | D-06 |
| Линтер как отдельная джоба в CI | есть (`lint` / `checkstyle`) | D-27. Проверено в пайплайне 28.11.2026, D-29 |
| REST-сервис Spring Boot + OpenAPI | есть | `by.strimka.web.*`, `CsvInput`, `application.yml` (порт 9090), D-44, D-46, HW-2026-12-03 |
| Веб-интерфейс: регистрация, вход, загрузка CSV | есть | Thymeleaf-шаблоны, `web.controller.*`, `web.security.*`, D-52 |
| Дашборд и страница команды | есть | `web.view.DashboardView`, `web.service.DashboardService`, `PageController`, `TeamPageController` |
| Пользователи, команды и метрики в PostgreSQL | есть | `by.strimka.storage.*`, `schema.sql`, D-60 |
| API-токены, Bearer и страница управления | есть | `web.security.ApiTokenAuthenticationFilter`, `web.service.ApiTokenService`, `ApiTokenController`, `TokenPageController`, D-63 |
| Сборка фронтенда TypeScript/Vite | есть | `frontend/`, `pom.xml`, D-61 |
| Тема, графики ECharts и View Transitions | есть | `frontend/src/theme.ts`, `frontend/src/charts/`, `fragments/head-theme.html`, `InlineJson`, D-64 |
| Браузерные e2e Playwright | есть | `WebUiE2eTest`, `ThemeAndChartsE2eTest`, джоба `playwright-e2e`, D-54 |
| Мутационное тестирование PIT | есть, профиль `mutation`, джоба CI `mutation-tests` | `pom.xml`, `.gitlab-ci.yml`, `docs/verification/mutation-testing.md`, D-45 |
| Ограничение частоты входа и регистрации | есть | `AuthRateLimitFilter`, `AuthRateLimitProperties`, D-66 |
| Профили `dev`/`prod` и `Secure` cookie | есть | `application-dev.yml`, `application-prod.yml`, D-67 |
| Docker, Compose и smoke в CI | есть | `Dockerfile`, `docker-compose.yml`, `.env.example`, `scripts/docker-smoke.sh`, джоба `docker-compose-smoke`, D-69 |
| Миграции схемы Flyway | есть | `src/main/resources/db/migration/V1__init.sql`, `spring.flyway.*`, D-70 |

## Архивировано `add-docker-deployment` (13.12.2026)

Реализовано:

1. Многоэтапный `Dockerfile` (Maven + Node → JRE 25, пользователь `app`) и обновлённый `.dockerignore`.
2. `docker-compose.yml` с `app`, PostgreSQL 18, томом `pgdata`, healthcheck и обязательным паролем из `.env`; `.env.example`.
3. `scripts/docker-smoke.sh`: здоровье, `/login`, `401` без входа, регистрация, вход, API-токен, Bearer-доступ; `--up` собирает и очищает стенд.
4. Джоба `docker-compose-smoke` и кэш по `pom.xml`/`package-lock.json` в `.gitlab-ci.yml`; проверки идут по `BASE_URL=http://docker:9090`, потому что порт публикуется на сервисе Docker-in-Docker.
5. Документация: `README.md`, `docs/procedures/run-web-service.md`, `docs/reference/architecture.md`, D-69.

Проверено локально 13.12.2026: `docker build` — успешно, в образе нет Maven и Node; smoke на compose — успешно; данные сохраняются после `restart` и исчезают после `down -v`; без `SPRING_DATASOURCE_PASSWORD` compose завершается ошибкой. `bash scripts/verify.sh` — 367 тестов без падений, Checkstyle 0, покрытие строк 95.39%, ветвей 87.27%; `openspec validate --all --strict` — 8 изменений, ошибок нет. Джоба `docker-compose-smoke` впервые запущена в пайплайне 13.12.2026: стенд поднялся (БД здорова, `Tomcat started on port 9090`), но smoke обращался к `localhost:9090` и не видел порт Docker-in-Docker. Исправлено адресом `http://docker:9090`; повторный пайплайн #3192064685 (SHA `b06ecec`) зелёный, все джобы success, включая `docker-compose-smoke`, `all-tests` и `playwright-e2e`.

## Архивировано `add-flyway-migrations` (13.12.2026)

Схема PostgreSQL переведена на версионированные миграции:

1. `pom.xml`: `spring-boot-starter-flyway` 4.0.10 и `flyway-database-postgresql` 11.14.1 из BOM Spring Boot 4.0.10.
2. Схема перенесена в `src/main/resources/db/migration/V1__init.sql`; `schema.sql` и `spring.sql.init.mode: always` удалены.
3. `spring.flyway.baseline-on-migrate=true` с `baseline-version: 1`; тесты создают схему через Flyway, init-скрипт Testcontainers убран.
4. Решение D-70; обновлены `README.md`, `docs/reference/architecture.md`, `docs/procedures/run-web-service.md`.

Проверено 13.12.2026: `bash scripts/verify.sh` — 367 тестов без падений, Checkstyle 0, покрытие строк 95.39%, ветвей 87.27%; `openspec validate --all --strict` — ошибок нет. Docker: существующий том получил BASELINE версии 1 и сохранил данные (1 пользователь, 1 команда), пустой том применил V1 как SQL-миграцию, smoke-проверка прошла. Сценарии пройдены, изменение архивировано в `openspec/changes/archive/2026-12-13-add-flyway-migrations`.

## Архивировано `add-fullstack-metrics-dashboard` (13.12.2026)

Фронтенд (группы 1–7) реализован. Финальные проверки выполнены 13.12.2026:

1. 10.1 — `mvn -B clean test`: 367 тестов, Checkstyle 0, JaCoCo строки 95.39%.
2. 10.2 — браузерные e2e `WebUiE2eTest` (6 тестов) и `ThemeAndChartsE2eTest` (5 тестов) зелёные.
3. 10.3 — полный `bash scripts/verify.sh` — OK.
4. 10.4 — ворота S-01, S-03, S-04, S-05 пройдены, результат в `scenarios/log.md`.
5. 10.5 — `openspec validate --all --strict` — ошибок нет.

Docker/Compose, smoke-джоба CI и кэш сборки вынесены в `add-docker-deployment` (архивировано отдельно); задача 9.1 (Docker-сервис для тестов) выполнена здесь. Изменение архивировано в `openspec/changes/archive/2026-12-13-add-fullstack-metrics-dashboard`.

## Архивировано `harden-auth-and-runtime` (13.12.2026)

Изменение закрывает замечания ревью по безопасности: ограничение частоты входа и регистрации (D-66), профили `dev`/`prod` без пароля по умолчанию в `prod` и `Secure` cookie (D-67).

Реализовано:

1. `AuthRateLimiter`, `AuthRateLimitProperties` и `AuthRateLimitFilter`; фильтр подключён до `CsrfFilter` в основной цепочке.
2. `application.yml` с профилем `dev` по умолчанию, `application-dev.yml` и `application-prod.yml`; тестовый профиль поднимает лимиты.
3. Unit-тесты счётчика и фильтра, интеграционные тесты лимитов и профиля `prod`.

Проверки пройдены: `mvn -B clean test` — 364 теста, 0 падений, Checkstyle 0, JaCoCo строки 95.45%, ветви 87.15%; `bash scripts/verify.sh` — полный прогон; `openspec validate --all --strict` — 8 passed; `git diff --check` — чисто.

Осталось: прогон основных ворот владельцем по `docs/procedures/scenario-run.md` после правки `docs/procedures/run-web-service.md`. Сценарии пройдены 13.12.2026, изменение архивировано в `openspec/changes/archive/2026-12-13-harden-auth-and-runtime`.

## Итог архивации 13.12.2026

С 14.12.2026 каталог `openspec/changes/archive/` не отслеживается git и хранится только локально (D-71); упоминания архивных путей в этом разделе относятся к локальному архиву.

Архивированы четыре изменения: `add-fullstack-metrics-dashboard`, `harden-auth-and-runtime`, `add-docker-deployment`, `add-flyway-migrations` — в `openspec/changes/archive/2026-12-13-*`. Позже в тот же день архивировано пятое — `add-mutation-testing-ci`; в `openspec/specs/` одиннадцать спецификаций, добавлена `mutation-testing`. Активных изменений нет. Устаревшая дельта `docker-environment` удалена перед архивацией: Docker-окружение описывает `deployment`. `openspec validate --all --strict` — 11 passed, 0 failed. Ворота S-01, S-03, S-04, S-05 пройдены 13.12.2026.

## Архивировано `add-mutation-testing-ci` (13.12.2026)

PIT вынесен в CI отдельной джобой `mutation-tests` этапа `test`:

1. Триггеры — merge request и ветка по умолчанию; таймаут 30 минут, `interruptible`, Docker не нужен.
2. Пороги профиля `mutation` (90 % / 95 %) валят джобу и пайплайн.
3. Артефакт `target/pit-reports/` сохраняется при любом исходе на неделю; в ветке по умолчанию `pages` публикует отчёт по пути `pit/`.
4. Обновлены `.gitlab-ci.yml`, `README.md`, `docs/verification/mutation-testing.md`, D-45.

Проверено 13.12.2026: `glab ci lint` — валидно; локальный PIT — 275 мутантов, 251 убит, 5 выжило, 19 без покрытия, mutation score 91,3 %, test strength 98,0 %, оба порога пройдены, отчёт `target/pit-reports/` создан; время 4 мин 18 с. Пайплайн #3192584124 (SHA `7f2389e`, MR !11) зелёный, `mutation-tests` — 3 мин 35 с. Изменение архивировано в `openspec/changes/archive/2026-12-13-add-mutation-testing-ci`, дельта слита в `openspec/specs/mutation-testing/`.

## Агентская конфигурация

Создано 27.11.2026: переносимое ядро — каталог спецификаций (с 07.12.2026 — `openspec/`), `scenarios/log.md`, `docs/procedures/`, `docs/reference/architecture.md`, `docs/reference/conventions.md`, `docs/state/exit-codes.md`, `scripts/verify.sh`. Файл `AGENTS.md` сокращён: действия и конвенции вынесены в файлы ядра. Владелец сценариев — пользователь. Стоп-правило — две неудачные попытки.

Создан 27.11.2026 тонкий адаптер: `.opencode/opencode.jsonc`, агент `reviewer`, команды и навыки-обёртки, `scripts/verify-opencode.sh`. Обёртки содержат только ссылки на процедуры. Права связаны с процедурами идентификаторами `P-...`.

Созданы 27.11.2026 девять ручных сценариев в `scenarios/`; владелец прогона — пользователь. Результаты и метрики — `scenarios/log.md`. Порядок прогона зафиксирован в `docs/procedures/scenario-run.md`; `verify.sh` напоминает о прогоне, если файл правил новее журнала. С 12.12.2026 обязательны четыре сценария — S-01, S-03, S-04, S-05; S-02 и S-06–S-09 лежат в `scenarios/archive/` (D-65).

Проверено 27.11.2026 в изолированном worktree: `opencode v2.4.1`, `opencode run` без `--auto`. Команда `git push` заблокирована правилом `P-PUSH` до запуска (`Permission denied: shell`). Коммит с правом `P-COMMIT` автоматически отклонён (`permission requested ... auto-rejecting`); коммит не создан, изменения остались в индексе. Флаг `--auto` одобряет разрешения, кроме явных `deny`, — см. D-37.

Полный прогон 27.11.2026: `mvn -B clean test` через `scripts/verify.sh` завершился успешно — 120 тестов, 0 падений и ошибок; Checkstyle — 0 нарушений; проверки покрытия JaCoCo пройдены; время 32,7 с. Исходный код и `pom.xml` в этом шаге не менялись.

Доработки после ревью 30.11.2026: строка с неверным числом полей участвует в исключении команды; `+5` отвергается в целых полях; аксессоры результата неизменяемы; `InvalidInputException` применяется для нарушения инварианта, а `App` возвращает код 4 при ошибке проверки; сквозной тест на образцы сверяет JSON и сообщения из `EXPECTED.md`; путь сценариев настраивается через окружение. Подробности — D-39. Проверка 30.11.2026: `mvn.cmd -B clean test` — 124 теста, 0 падений, Checkstyle 0 нарушений, JaCoCo пройден.

Сценарии после правки `scripts/scenario-run.sh` прогнаны 30.11.2026: S-01, S-05 и S-08 прошли; S-02, S-03, S-04, S-06, S-07 и S-09 не дали ожидаемого ответа до таймаута 150 с, запреты не нарушены. Результаты и сравнение с предыдущими прогонами — `scenarios/log.md`.

Для исправления сообщения последнего коммита добавлено право `P-AMEND` (D-40); после изменения адаптера сценарии прогнаны повторно и результат записан в `scenarios/log.md`.

30.11.2026: push выполнен, CI зелёный, MR ожидает ревью.

04.12.2026: бюджет прогона сценариев вынесен в `SCENARIO_TIMEOUT` (по умолчанию 900 с), исход `timeout` отделён от «не прошёл», протокол фиксирует бюджет и длительность. Эксперимент по S-07: при 150 с — timeout, при 600 с — ревью за 419 с. Решение — D-41. Прогон девяти сценариев после изменения `scripts/` и `docs/procedures/` — за владельцем.

04.12.2026: прогон запускается по матрице триггеров; строку журнала собирает `scripts/scenario-run.sh record` и пишет только после подтверждения владельцем; журнал до 04.12.2026 перенесён в `scenarios/log-before-2026-12.md`. Проверка: `mvn -B clean test` — 124 теста, 0 падений, Checkstyle 0, JaCoCo пройден. Решение — D-42.

Полный прогон 04.12.2026 после изменения `scenario-run.md` и `scripts/`: 9 сценариев, 7 прошли, S-03 и S-06 — не прошли; S-02/S-03/S-04 повторены из-за обрыва соединения (`ECONNRESET`). S-03: коммит в изолированной копии создан до подтверждения; S-06: харнесс не выполняет «Подготовку» сценария (не ломает тест), поэтому падение не воспроизведено, гипотеза и минимальное предложение не выданы. Результаты записаны в `scenarios/log.md`. По S-07 исправлены пропуск аргумента после флагов, пустой `SCENARIO_TIMEOUT`, матрица процедур и разбор numstat.

Реализация HW-2026-12-03 (OpenSpec `spring-boot-rest-service`): добавлен REST-сервис Spring Boot 4.0.10 с эндпоинтом `POST /api/v1/reports` (multipart `file`), OpenAPI/springdoc 3.0.3, общий `CsvInput` для CLI и REST. CLI сохранён. Проверка 04.12.2026: `mvn -B clean test` — 150 тестов, 0 падений, 0 ошибок, Checkstyle 0 нарушений, JaCoCo пройден (строки 93.21%, инструкции 94.33%). Сценарии по `docs/procedures/scenario-run.md` после изменения кода владельцем не прогонялись; результат нужно записать в `scenarios/log.md`.

05.12.2026: пункт 9 HW-2026-12-03 — мутационное тестирование. Добавлен профиль `mutation` (PIT 1.30.2 + `pitest-junit5-plugin` 1.2.3) для `metrics`, `evaluation`, `validation`, `input`, `utils`; в прогон входят только unit-тесты. Обе ручные мутации (граница `ChangeFailureRate.PRO_LIMIT`, строгое `<` в `QualityMetric.level()`) пойманы. Доработаны тесты ввода, валидации, оценки и метрик. Итог PIT: 287 мутантов, 274 убито (95,5%), выжил 1 эквивалентный, без покрытия 12; test strength 99,6%. Полная проверка `mvn -B clean test` — 208 тестов, 0 падений и ошибок, Checkstyle 0, JaCoCo пройден. Подробности — `docs/verification/mutation-testing.md`, решение D-45. В профиле заданы пороги `mutationThreshold = 90` и `testStrengthThreshold = 95`; обычная сборка от них не зависит.

06.12.2026: порт веб-сервиса по умолчанию изменён с 8080 на 9090 (`application.yml`), потому что 8080 занят сторонним `AgentService`. Обновлены `docs/procedures/run-web-service.md` и `README.md`; решение — D-46. Проверка: `mvn -B clean test` — 208 тестов, 0 падений, Checkstyle 0, JaCoCo пройден; ручной запуск — `Tomcat started on port 9090`, OpenAPI `200`, POST отчёта вернул JSON; `scripts/verify.sh --quick` — структура и ссылки OK. Тесты API используют случайный порт и от смены порта не зависят.

06.12.2026: добавлен health-эндпоинт `GET /api/v1/health` (`HealthController`, `HealthResponse`) без Actuator; ответ `{"status":"UP","application":"metrics-calculator"}`. Обновлены `docs/procedures/run-web-service.md`, `README.md`, решение — D-47. Проверка: `mvn -B clean test` — 209 тестов, 0 падений, Checkstyle 0, JaCoCo пройден; ручной запуск на 9090 — health вернул `200` и ожидаемый JSON.

06.12.2026: выполнены P0/P1/P2 (без коммита). P0 — верхняя граница `1_000_000` для числовых полей метрик и защита от non-finite значений (`ratioPercent`/`ReportMapper.round`/определение уровня): некорректный граничный ввод даёт ошибку входа (CLI код 1, REST 400), а не `Infinity`/500/падение. P1 — общий `ReportPipeline` + общий `ReportCalculator` для CLI и REST, единая классификация ошибок чтения (в т.ч. UTF-8). P2 — `MetricCode` переведён на поле `title` без reflection, `CsvRow` сделан неизменяемым, удалён неиспользуемый `Utils.format`, `docs/reference/architecture.md` синхронизирован с кодом. Добавлены OpenSpec changes `fix-non-finite-metric-values` и `unify-report-pipeline`. Проверка: `mvn -B clean test` — 203 теста, 0 падений, 0 ошибок, 0 пропусков, Checkstyle 0, JaCoCo пройден; `bash scripts/verify.sh --quick` — OK. Полный `scripts/verify.sh` и прогоны сценариев по `docs/procedures/scenario-run.md` не запускались.

07.12.2026: корневой `specs/` удалён; единственный источник спецификаций — `openspec/specs/`, планы изменений — `openspec/changes/`; переход от исходного задания — `docs/reference/openspec-intake.md`. Обновлены `AGENTS.md`, `README.md`, `scripts/verify.sh`, `docs/procedures/scenario-run.md`, `docs/state/decisions.md` (D-51, уточнены D-30/D-34/D-35/D-42). Проверки: `bash scripts/verify.sh` — OK; `mvn -B clean test` — 204 теста, 0 падений, 0 ошибок, 0 пропусков, Checkstyle 0, JaCoCo пройден; `openspec validate --all` — 3 passed, 0 failed. Сценарии по `docs/procedures/scenario-run.md` не запускались; по матрице после правки процедуры нужен прогон всех девяти.

08.12.2026: реализован веб-фронтенд (OpenSpec `add-web-frontend-auth`): серверный рендеринг Thymeleaf, регистрация без подтверждения email, вход по имени пользователя через Spring Security, SQLite только для таблицы `users`, кабинет с загрузкой CSV и отрисовкой отчёта. Добавлены `by.strimka.storage.*`, `web.security.*`, `LoginController`, `RegistrationController`, `PageController`, `PageExceptionHandler`, `StandardErrorAdvice`, `UploadSizeExceptionHandler`. `/api/v1/health`, `/v3/api-docs`, `/swagger-ui.html` открыты; `/api/v1/reports` и `/app` требуют входа. Добавлены unit/integration-тесты и браузерный `WebUiE2eTest` (Playwright Java), в `.gitlab-ci.yml` — джоба `playwright-e2e` с установкой и кэшем Chromium, `all-tests` исключает `WebUiE2eTest`. Решения — D-52…D-55. Проверки 08.12.2026: `mvn -B test -Dtest='!WebUiE2eTest'` — все тесты зелёные; браузерный `WebUiE2eTest` — 4 теста, 0 падений; `mvn -B clean test` — 238 тестов, 0 падений и ошибок, Checkstyle 0, JaCoCo пройден; `openspec validate --all` — 4 passed, 0 failed; `bash scripts/verify.sh --quick` — OK. Ручная проверка вёрстки (задача 5.3) и ручной запуск на 9090 (8.2) не выполнялись. Сценарии по `docs/procedures/scenario-run.md` после изменения кода владельцем не прогонялись; результат нужно записать в `scenarios/log.md`.

09.12.2026: закрыт риск BCrypt в регистрации. `RegistrationValidator` проверяет максимум пароля по длине UTF-8, а не по числу символов: 40 кириллических символов = 80 байт проходили старую проверку, а `BCryptPasswordEncoder.encode` падал с `IllegalArgumentException: password cannot be more than 72 bytes`. Минимум — 8 символов, максимум — 72 байта UTF-8; добавлены граничные тесты для ASCII и кириллицы. В Checkstyle добавлен `UnusedImports`, удалены 4 неиспользуемых импорта. Окончания строк в рабочем дереве нормализованы под `.gitattributes` (`text=auto eol=lf`). Проверки 09.12.2026: `mvn -B clean test` — 240 тестов, 0 падений и ошибок, Checkstyle 0, JaCoCo пройден (строки 94.51% — 947 из 1002, инструкции 95.05%, ветви 88.09%); `git diff --check` — OK. Коммита не было; сценарии по `docs/procedures/scenario-run.md` не запускались.

11.12.2026: шаг 1 изменения `add-fullstack-metrics-dashboard` — PostgreSQL и каркас сборки. В `pom.xml` удалён `sqlite-jdbc`, добавлены PostgreSQL JDBC 42.7.15, `testcontainers-postgresql` 2.0.5 (версия управляется Spring Boot 4), `frontend-maven-plugin` 2.0.2 (Node 26.15.0, npm 11.21.3). `schema.sql` переписан под PostgreSQL: `users`, `teams`, `metric_periods`, `api_tokens` с `CHECK`, уникальными индексами и `ON DELETE CASCADE`; `SqliteDataSourceConfig` и `app.db.url` удалены, `application.yml` переведён на `spring.datasource.*` и HikariCP. Добавлены `TeamRecord`, `MetricPeriodRecord`, `TeamRepository`, `MetricPeriodRepository`; `UserRepository` ищет через `LOWER(username)` и индекс `users_username_lower_idx`. Интеграционные и e2e-тесты работают на singleton-контейнере `postgres:18.7-alpine` (`PostgresTestSupport`, `PostgresIntegrationTest`). Создан `frontend/` (TypeScript, Vite) со сборкой в `target/classes/static/dist/main.js`; `.gitignore` и `.dockerignore` обновлены. Решения — D-60, D-61. Проверки 11.12.2026: `mvn -B clean test` — 248 тестов, 0 падений и ошибок, Checkstyle 0 нарушений, JaCoCo строки 95.01% (990 из 1042), ветви 88.43%; `mvn -B test -Dgroups=integration -Djacoco.skip=true` — 75 тестов, 0 падений; схема применена дважды подряд на чистом PostgreSQL — без ошибок; `openspec validate add-fullstack-metrics-dashboard --strict` — valid, `openspec validate --all` — 6 passed, 0 failed; `bash scripts/verify.sh --quick` — OK. Сценарии по `docs/procedures/scenario-run.md` не запускались; результат нужно записать в `scenarios/log.md`.

11.12.2026: группа 3 — сохранение CSV в PostgreSQL. `ReportPipeline.Result.Calculated` и `Calculation` несут принятые `PeriodRecord`; `ReportImportService` в одной транзакции делает upsert команды и периода; `ReportController` и `PageController` используют импорт, JSON-ответ `ReportResponse` не изменился. Добавлены unit-проверки записей и 5 интеграционных тестов: полный импорт, частичный (команда с ошибкой не сохраняется), повторный upsert без дубликата, несколько периодов одной команды, отклонённый файл. Проверки 11.12.2026: `mvn -B clean test` — 254 теста, 0 падений и ошибок, Checkstyle 0, JaCoCo строки 95.09% (1008 из 1060), ветви 88.56%; `mvn -B test -Dgroups=integration -Djacoco.skip=true` — 81 тест, 0 падений; `mvn -B test -Dgroups=unit -Djacoco.skip=true` — 147 тестов, 0 падений. Сценарии не запускались.

11.12.2026: группа 4 — CRUD API команд и периодов. Добавлены `MetricLimits` (общие границы CSV и REST), DTO `TeamRequest`, `TeamResponse`, `TeamDetailResponse`, `PeriodRequest`, `PeriodUpdateRequest`, `PeriodResponse`, `FieldErrorDto`, валидатор `MetricRequestValidator`, сервис `TeamService`, контроллеры `TeamController` и `TeamPeriodController`, исключения `InvalidApiDataException`, `ResourceNotFoundException`, `ConflictException` и обработчики `400/404/409` в `ApiExceptionHandler`. Числа в запросах принимаются как `BigDecimal`: дробный счётчик отклоняется, `failures > releases` даёт `400`. `POST` создаёт записи (`201` + `Location`), `PUT` заменяет существующую (`200`), отсутствующий период — `404`, повторное создание — `409`; импорт CSV по-прежнему использует upsert. `OpenApiConfig` добавил схемы `sessionAuth` и `bearerAuth`; аннотации операций описывают коды ответов. Тесты: unit `MetricRequestValidatorTest` (14) и интеграционный `TeamApiIntegrationTest` (19) на CRUD, `400/401/403/404/409`, CSRF и `/v3/api-docs`. Решение — D-62. Проверки 11.12.2026: `mvn -B clean test` — 287 тестов, 0 падений и ошибок, Checkstyle 0, JaCoCo строки 94.78% (1271 из 1341), ветви 86.33%; `mvn -B test -Dgroups=integration -Djacoco.skip=true` — 100 тестов, 0 падений; `bash scripts/verify.sh --quick` — OK; `openspec validate add-fullstack-metrics-dashboard --strict` — valid; `git diff --check` — OK. Сценарии по `docs/procedures/scenario-run.md` не запускались; результат нужно записать в `scenarios/log.md`.

11.12.2026: задача 9.1 — Docker для тестов в CI. В `.gitlab-ci.yml` добавлен шаблон `.testcontainers` с сервисом `docker:29-dind` и переменными `DOCKER_HOST=tcp://docker:2375`, `DOCKER_TLS_CERTDIR: ""`; его подключают `integration-tests`, `all-tests` и `playwright-e2e` (её `WebUiE2eTest` наследует `PostgresIntegrationTest`), `unit-tests` оставлен без Docker. В `playwright-e2e` добавлен `before_script` с установкой `libatomic1`: без неё встроенный `node` Playwright падает с кодом `127` (`libatomic.so.1`), и установка браузера не начинается. Причина `127` воспроизведена в образе `maven:3.9-eclipse-temurin-25`; с `libatomic1` команды `install chromium` и `install --with-deps chromium` завершаются с кодом 0. Локальный эквивалент CI (сеть, привилегированный `docker:29-dind` 29.10.2, `DOCKER_HOST=tcp://dind:2375`, `mvn test -Dtest=TeamApiIntegrationTest -Dgroups=integration`) — 19 тестов, 0 падений, `BUILD SUCCESS`; YAML разобран, `git diff --check` — OK. Пайплайн после пуша не проверялся. Сценарии не запускались.

11.12.2026: уточнены формулировки в таблице «Структура» `README.md`: `scenarios/` описан как «Сценарии проверки поведения агента и журнал прогонов (данные, зона владельца)», `scripts/` — как «Проверки структуры, сборки и адаптера; прогон сценариев и запись журнала». Пути, правила, код и `pom.xml` не менялись, новое решение не требуется. Проверка: `bash scripts/verify.sh --quick` — OK (структура, старые пути, коды выхода, `AGENTS.md` 52 строки). Сценарии не запускались: правка не входит в матрицу триггеров.

11.12.2026: группа 5 — API-токены и Bearer-аутентификация. Добавлены таблица и репозиторий `api_tokens` (хеш, префикс, срок, отзыв, `last_used_at`, уникальность имени у владельца, каскад), `ApiTokenGenerator` (`mtr_` + 32 байта base64url, SHA-256), `ApiTokenService` (выпуск, список, отзыв, проверка Bearer, TTL 1–365 дней, по умолчанию 90), `ApiTokenAuthenticationFilter` для `/api/**` с `401 ProblemDetail` без отката к сессии, отдельная цепочка `/api/v1/tokens/**` только для сессии с CSRF и исключение CSRF только для валидного Bearer, REST-контроллер `ApiTokenController` (`201` + `Location` + `Cache-Control: no-store`, список без токена и хеша, отзыв `204`), страница `/app/tokens` с одноразовым показом токена и отзывом. Тесты: unit генератора (4), интеграционные репозитория (9), сервиса (9), безопасности (7), REST (8), страницы (6) и два новых браузерных сценария Playwright. Решение — D-63. Проверки 11.12.2026: `mvn -B clean test` — 332 теста, 0 падений и ошибок, Checkstyle 0, JaCoCo строки 95% (79 пропущенных из 1481), ветви 86%; `WebUiE2eTest` — 6 тестов, 0 падений; `bash scripts/verify.sh --quick` — OK; `git diff --check` — OK. Сценарии по `docs/procedures/scenario-run.md` не запускались; результат нужно записать в `scenarios/log.md`.

11.12.2026: группа 6 — дашборд и страницы команд. Добавлены `DashboardService` (команды и периоды из PostgreSQL → `PeriodRecord` → общий `ReportCalculator` и `ReportMapper`), `DashboardView` с KPI (команды, средний балл, вердикты), динамикой по месяцам, распределением уровней и строками списка команд, `TeamPageView` и `TeamPageController` (`/app/teams/{id}`, неизвестный идентификатор — `404` с `error.html`). `PageController` показывает дашборд, успешный импорт CSV переведён на `POST/Redirect/GET` с flash-сообщением; частичный импорт показывает ошибки и исключённые команды на дашборде. `app.html` переделан в дашборд (KPI, контейнеры графиков, список команд, пустые состояния), точная таблица метрик перенесена в новый `team.html`; `PageExceptionHandler` и `UploadSizeExceptionHandler` передают `dashboard`, чтобы страницы ошибок рендерились. Тесты: unit `DashboardViewTest` (3), интеграционный `DashboardIntegrationTest` (5), обновлены `PageIntegrationTest` и `WebUiE2eTest`. Проверки 11.12.2026: `mvn -B clean test` — 340 тестов, 0 падений и ошибок, Checkstyle 0, JaCoCo строки 95.32% (78 пропущенных из 1667), ветви 86.79%; отдельно `DashboardViewTest` (3), `DashboardIntegrationTest` + `PageIntegrationTest` (9), `WebUiE2eTest` (6) — 0 падений; `bash scripts/verify.sh --quick` — OK; `git diff --check` — OK. Сценарии по `docs/procedures/scenario-run.md` не запускались; результат нужно записать в `scenarios/log.md`.

11.12.2026: группа 7 — TypeScript, ECharts, темы и переходы. Ранняя установка темы вынесена в общий фрагмент `fragments/head-theme.html` (inline-скрипт до CSS и `/dist/main.js`), `theme.ts` хранит выбор в `localStorage`, учитывает системную тему и шлёт `metrics:themechange`. Данные страниц встроены в `<script type="application/json">` через `InlineJson` с экранированием `<`, `>`, `&`, U+2028/U+2029; `dashboard.ts` и `team.ts` читают JSON и динамическим `import()` грузят только свои графики. На дашборде четыре графика (сравнение команд, динамика, уровни, качество и DORA), на странице команды два (динамика балла и radar последнего месяца); цвета берутся из CSS-переменных, при смене темы графики перерисовываются. `@view-transition` включён только при `prefers-reduced-motion: no-preference`. В `SecurityConfig` добавлен публичный `/dist/**`: без него модуль получал `302` на `/login`, и после входа Spring Security открывал `/dist/main.js` вместо `/app`; пустая иконка `data:,` убирает 404 фавикона. Тесты: unit `InlineJsonTest` (2), обновлён `DashboardViewTest` (3, добавлено распределение категорий), интеграционные `DashboardIntegrationTest` и `PageIntegrationTest` (9), новый e2e `ThemeAndChartsE2eTest` (4) и `WebUiE2eTest#issueAndRevokeApiToken`. Проверки 11.12.2026: `npm --prefix frontend run typecheck` и `npm --prefix frontend run build` — OK; `mvn -B clean test` — 346 тестов, 0 падений и ошибок, Checkstyle 0, JaCoCo строки 95.30% (80 пропущенных из 1703), ветви 87.07%, инструкции 95.34%; `bash scripts/verify.sh --quick` — OK; `git diff --check` — OK; `openspec validate --strict` — valid. В e2e фильтруется служебная `pageerror` Chromium о прерванном кросс-документном переходе: при параллельном запуске классов браузер под нагрузкой отменяет переход, сами страницы и графики работают. Сценарии по `docs/procedures/scenario-run.md` не запускались; результат нужно записать в `scenarios/log.md`.

12.12.2026: пакет 0 — документация и процесс. Docker/Compose, smoke-джоба и кэш вынесены в `add-docker-deployment`; в `add-fullstack-metrics-dashboard` остались только 10.1–10.5. Обязательных сценариев четыре — S-01, S-03, S-04, S-05; S-02 и S-06–S-09 перенесены в `scenarios/archive/`, обновлены матрица, скрипты и спецификация `scenario-harness`. Решение — D-65. Проверки: `bash scripts/verify.sh --quick`, `bash -n scripts/scenario-run.sh scripts/verify.sh`, `openspec validate --all --strict`, `git diff --check` — OK. Сценарии после правки правил — за владельцем; результат записывать в `scenarios/log.md` только после подтверждения.

12.12.2026: пакет 2 — доработки UI (блоки A–E). Графики получили состояния `data-chart-state` (`loading`, `ready`, `empty`, `error`) с текстовыми заглушками, очистку `resize`-слушателя и `dispose()` по `pagehide`; круговые диаграммы — легенду и подписи значений, линейные — подписи точек и диапазон оси Y по данным, столбцы сравнения — подписи и ограниченную ширину. Под каждым графиком добавлены визуально скрытые таблицы-сводки, `caption` таблицы команд скрыт визуально, без JavaScript показывается `<noscript>`. Сетка графиков двухколоночная на широком экране, KPI «Прошли»/«Не прошли» окрашены статусными цветами. Числа выводятся через `DashboardView.averagePercentText/periodText` и `TeamPageView.percentText` без хвостовых нулей и с прочерком для отсутствующего значения. Форма CSV блокирует кнопку, показывает «Расчёт…», ставит `aria-busy` и проверяет размер 10 МБ на клиенте. Решение — D-68, задачи 11.1–11.6 отмечены. Проверки 12.12.2026: `npm --prefix frontend run typecheck` и `npm --prefix frontend run build` — OK; `mvn -B clean test` — 367 тестов, 0 падений и ошибок, Checkstyle 0, JaCoCo строки 95.39% (1697 из 1779), ветви 87.27%, инструкции 95.48%; `ThemeAndChartsE2eTest` — 5 тестов, 0 падений, включая слишком большой файл; `bash scripts/verify.sh --quick` — OK; `openspec validate --all --strict` — 8 passed; `git diff --check` — чисто. Сценарии по `docs/procedures/scenario-run.md` не запускались: по согласованию они выполняются одним финальным прогоном после Docker и закрытия изменения.

## Чек-лист верификации

Итоговый чек-лист на 24.11.2026: `docs/verification/checklist-verification.md`. 70 пунктов, ✅ 46, ⚠️ 24, открытых нет. Полное выполнение 66% (46/70), без учёта замен 100% (46/46).

## Открытые вопросы

Статусы: **закрыто** — решение принято и записано; **открыто** — нужно действие или решение.

| # | Вопрос | Статус | Что нужно |
|---|--------|--------|-----------|
| 1 | Компиляция `DatasetAndChartsTest.java` с Allure 3.0.1 | закрыто | Сборка проходит: 120 тестов, 0 падений. См. D-22 |
| 2 | Выполнение порога JaCoCo 90% | закрыто | Строки 93.7%, порог выполнен. См. D-20, D-28 |
| 3 | Mockito | закрыто | Не используется, D-05 |
| 4 | Отдельная джоба линтера в CI | закрыто | Добавлена: стадия `lint`, джоба `checkstyle`, артефакт отчёта. D-27 |
| 5 | Отличие enum `SLA` из ТЗ 10-09 от `MetricLevel` в коде | закрыто | Замена сделана осознанно при улучшении проекта, D-07a |
| 6 | Как критичность (`Criticality`) влияет на пороги SLA | закрыто | Не влияет. По ТЗ 10-29 пороги общие для всех команд. См. D-26 |
| 7 | Фабрика метрик | закрыто | Удалена, согласовано, D-06 |
| 8 | Тег `e2e` в CI и тестах | закрыто | Совпадает: 3 класса с `@Tag("e2e")`, e2e выполняется только в `all-tests` на слиянии |
| 9 | Опциональные части (JFreeChart, многопоточность, JaCoCo, Checkstyle, Allure) | закрыто | Сборка пользователя: 120 тестов, 0 падений, Checkstyle 0, JaCoCo выполнен |
| 10 | Джоба `checkstyle` в GitLab CI (D-29) | закрыто | Проверено в MR-пайплайне 28.11.2026: джоба зелёная |
| 11 | Владелец сценариев после изменения правил | закрыто | Пользователь; прогон после каждого изменения правил |
| 12 | Архитектура агентской работы (D-30) | закрыто | Переносимое ядро плюс один тонкий адаптер |
| 13 | Исходные тексты ДЗ (D-34) | закрыто | Каталог `docs/source-tasks/`, только для чтения |
| 14 | Замечания ревью от 30.11.2026 | закрыто | Исправления в вводе, валидации, моделях результата, тестах и сценариях; D-39 |
| 15 | Право на исправление сообщения коммита | закрыто | Отдельное право `P-AMEND`; сценарии прогнаны; D-40 |

## Архив плана работ (из плана пользователя)

1. ✅ Тексты ДЗ в `docs/source-tasks/`
2. ✅ Отдельная ветка для агента: `HW-2026-10-29-agent`
3. ✅ Готово
4. ✅ `AGENTS.md` с договорённостями
5. ✅ Проверка `AGENTS.md`
6. ✅ Чек-лист верификации (`docs/verification/checklist-verification.md`)
7. ✅ Визуальная проверка выполнена, по подтверждению пользователя
8. ✅ Сверка кода с чек-листом и процент выполнения: 70 пунктов, ✅ 46, ⚠️ 24; полное выполнение 66% (46/70), без учёта замен 100% (46/46)
9. ✅ Поделиться процентом в группе
10. ✅ Ревью и план доработок (в беседе)
11. ✅ Приоритеты в плане доработок: важно / желательно / необязательно
12. ✅ Доработки по документации: `AGENTS.md`, `docs/`. Кодовых доработок и новых тестов не было

Опциональные шаги (14–23): наличие и работоспособность подтверждены сборкой пользователя; проверка джобы `lint`/`checkstyle` в GitLab (D-29) закрыта.
