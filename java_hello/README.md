# Калькулятор метрик: качество и DORA

Приложение читает CSV с данными команд по месяцам, считает восемь метрик — четыре метрики качества и четыре метрики DORA, определяет уровень каждой метрики и итоговую оценку команды, выводит отчёт в консоль и записывает JSON рядом с входным файлом. Доступны REST API и веб-интерфейс с регистрацией и входом.

## Требования

- Java 25 и Maven. Версии зависимостей и настроек сборки — в `pom.xml`.
- Для сборки из Maven дополнительные программы не нужны: `frontend-maven-plugin` сам ставит Node 26.15.0 и npm 11.21.3 в `target/node`.
- Для правок в `frontend/` и ручной сборки нужны Node 26 и npm 11.
- Для запуска через Docker — Docker 29 с плагином Compose (проверено на `docker compose` v5).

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

## Запуск в Docker

Docker-образ собирается в два этапа: Maven с Node собирает фронтенд и jar, а запуск идёт на JRE 25 от непривилегированного пользователя. Compose поднимает приложение и PostgreSQL 18.

1. Скопируйте шаблон и задайте пароль:

```bash
cp .env.example .env
```

В `.env` замените `change-me` в `POSTGRES_PASSWORD` и `SPRING_DATASOURCE_PASSWORD` на один и тот же пароль.

2. Соберите и запустите:

```bash
docker compose up -d --build
```

3. Проверьте <http://localhost:9090/api/v1/health> — ответ `200` и `{"status":"UP",...}`. Регистрация и вход — на <http://localhost:9090/register>. Схему при старте создаёт Flyway из `db/migration`; базы, созданные прежним `schema.sql`, получают baseline версии 1 без потери данных.

Полезные команды:

```bash
docker compose logs -f app          # логи приложения
docker compose restart              # перезапуск без потери данных
docker compose stop                 # остановка, том сохраняется
docker compose down                 # удалить контейнеры, том сохраняется
docker compose down -v              # удалить контейнеры и данные PostgreSQL
bash scripts/docker-smoke.sh --up   # сборка, smoke-проверка и очистка стенда
```

`scripts/docker-smoke.sh --up` проверяет здоровье, `/login`, `401` без входа, регистрацию, вход, выпуск API-токена и `GET /api/v1/teams` с Bearer и без него. Без `--up` скрипт проверяет уже запущенный стенд; адрес задаётся `BASE_URL`.

Профиль `prod` включает `Secure`-cookie, поэтому для локального HTTP в `.env` стоит `SESSION_COOKIE_SECURE=false`. За HTTPS-прокси установите `true`. Пароль базы обязателен: без `SPRING_DATASOURCE_PASSWORD` compose завершается ошибкой и не подставляет `metrics/metrics`.

### CI: smoke и кэш

- Джоба `docker-compose-smoke` (MR и ветка по умолчанию) собирает образ, поднимает стенд, выполняет `scripts/docker-smoke.sh --up`, удаляет контейнеры и том, а при падении сохраняет `target/docker-smoke/compose.log` артефактом. Стенд проверяется по адресу `http://docker:9090`: compose работает на демоне Docker-in-Docker, поэтому опубликованный порт доступен на хосте сервиса `docker`, а не на `localhost` джобы.
- Кэш Maven и frontend-сборки — `.m2/repository/`, `.npm/`, `frontend/node/`, `target/node/`; ключ считается по `pom.xml` и `frontend/package-lock.json`. Каталог npm задаётся через `NPM_CONFIG_CACHE`, потому что GitLab не кэширует `~/.npm`.
- В `Dockerfile` слои Maven и npm используют BuildKit-кэш (`--mount=type=cache`), поэтому повторная сборка образа не скачивает зависимости заново.

## Мутационное тестирование

PIT входит в пайплайн отдельной джобой `mutation-tests` (merge request и ветка по умолчанию) и запускается через профиль `mutation`; обычная сборка `mvn -B clean test` его не использует. Джоба падает, если mutation score ниже 90 % или test strength ниже 95 %.

```bash
mvn -B -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage
```

Охват: `metrics`, `evaluation`, `validation`, `input`, `utils`; в прогон входят только unit-тесты, Docker не нужен.
Отчёт: `target/pit-reports/index.html`. В CI он сохраняется артефактом джобы `mutation-tests` при любом исходе на неделю, а в ветке по умолчанию публикуется в GitLab Pages по пути `pit/` рядом с Allure:
`https://<namespace>.gitlab.io/<project>/pit/index.html`.
Итоги, разбор выживших и ограничения —
[docs/verification/mutation-testing.md](docs/verification/mutation-testing.md).
Пороги заданы в профиле: `mutationThreshold = 90`, `testStrengthThreshold = 95` (D-45 в `docs/state/decisions.md`).

## Браузерные тесты

Сквозные проверки интерфейса используют Playwright Java. Один раз установите Chromium:

```bash
mvn -B exec:java -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.classpathScope=test -Dexec.args="install chromium"
```

Запуск только браузерных сценариев (регистрация, вход, отчёт, ошибки, темы и графики):

```bash
mvn -B test -Dtest='WebUiE2eTest,ThemeAndChartsE2eTest' -Djacoco.skip=true
```

E2e открывают страницы с собранным `/dist/main.js`; при запуске с `-Dskip.npm` сначала выполните `npm --prefix frontend run build`.

Артефакты Playwright при необходимости складываются в `test-results/` и `playwright-report/`; оба каталога не коммитятся.

## Сборка фронтенда

Maven вызывает Vite в фазе `generate-resources`, поэтому `mvn -B clean test` собирает фронтенд сам. Для ручной сборки и проверки типов:

```bash
npm --prefix frontend ci
npm --prefix frontend run typecheck
npm --prefix frontend run build
```

`npm run build` кладёт в `target/classes/static/dist` файлы `main.js`, `dashboard.js`, `team.js` и `mount.js` (ECharts) с фиксированными именами. Страницы ссылаются на `/dist/main.js`; ECharts грузится лениво только там, где есть графики. Сборка без Node: `mvn -B clean test -Dskip.npm`.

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

Сервис по умолчанию слушает порт `9090`. Лимит размера загружаемого CSV — 10 МБ. Вариант с приложением и PostgreSQL в Docker описан в разделе «Запуск в Docker».

Без активного профиля используется `dev`: база доступна по локальным `metrics/metrics`, а cookie сессии работает по HTTP. В рабочем окружении включите `SPRING_PROFILES_ACTIVE=prod` и задайте `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` и `SPRING_DATASOURCE_PASSWORD`: в `prod` значений по умолчанию нет, а cookie сессии получает `Secure`.

`POST /login` и `POST /register` ограничены по частоте. По умолчанию разрешено 10 попыток входа в минуту и 5 попыток регистрации за 10 минут с одного адреса; при превышении сервис возвращает `429` с заголовком `Retry-After`. Лимиты задаются в `application.yml`.

### Веб-интерфейс

1. Откройте <http://localhost:9090/register>, создайте пользователя (имя 3–32 символа, пароль не короче 8 символов и не длиннее 72 байт UTF-8).
2. Войдите на <http://localhost:9090/login>.
3. В кабинете <http://localhost:9090/app> загрузите CSV и нажмите «Рассчитать». На дашборде появятся KPI и четыре графика: сравнение команд, динамика по месяцам, уровни метрик, качество и DORA.
4. Откройте команду из списка: на `/app/teams/{id}` есть свои графики (динамика балла и radar метрик последнего месяца) и точная таблица значений.
5. Переключатель в шапке меняет светлую и тёмную тему; выбор сохраняется в браузере, первый визит учитывает системную тему. При `prefers-reduced-motion` переходы между страницами отключены.
6. На странице <http://localhost:9090/app/tokens> выпустите API-токен для внешних клиентов; исходное значение показывается один раз.

Данные хранятся в PostgreSQL; параметры подключения задаются через `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` и `SPRING_DATASOURCE_PASSWORD`. Email необязателен и не подтверждается. Выход — кнопка в кабинете (`POST /logout`).

### Пример запроса к API

API требует входа и CSRF-токен, поэтому пример ниже сначала входит по форме и сохраняет cookie:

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

В PowerShell используйте `curl.exe`. Ответ содержит поля `report`, `errors` и `excludedTeams`. При ошибке файла или отсутствии оцениваемых команд возвращается `400` с `application/problem+json` и списком `errors`; при превышении лимита — `413`; при внутренней ошибке — `500` без внутренних деталей; без входа — `401`, без CSRF-токена — `403`.

Проверка доступности: `GET http://localhost:9090/api/v1/health` возвращает `{"status":"UP","application":"metrics-calculator"}` и не требует входа.

### Команды и периоды

Сохранённые команды и метрики доступны через CRUD API. Все операции требуют входа сессией либо API-токеном в заголовке `Authorization: Bearer`; изменяющие запросы с сессией дополнительно требуют CSRF-токен, а запрос с Bearer — нет.

| Метод и путь | Назначение | Успех |
| --- | --- | --- |
| `GET /api/v1/teams` | список команд | `200` |
| `POST /api/v1/teams` | создать команду | `201` + `Location` |
| `GET /api/v1/teams/{id}` | команда с периодами | `200` |
| `PUT /api/v1/teams/{id}` | изменить команду | `200` |
| `DELETE /api/v1/teams/{id}` | удалить команду и её периоды | `204` |
| `GET /api/v1/teams/{id}/periods` | периоды команды | `200` |
| `POST /api/v1/teams/{id}/periods` | добавить период | `201` + `Location` |
| `PUT /api/v1/teams/{id}/periods/{year}/{month}` | заменить метрики периода | `200` |
| `DELETE /api/v1/teams/{id}/periods/{year}/{month}` | удалить период | `204` |

Тело команды: `{"name":"Payments","purpose":"Платежи","criticality":"BestEfforts"}`; критичность — `BestEfforts`, `BusinessCritical` или `MissionCritical`. Тело периода содержит `year`, `month` и девять метрик (`prodBugs`, `closedTasks`, `testBugs`, `testingTime`, `leadTime`, `changesLeadTime`, `releases`, `failures`, `mttr`); счётчики — целые, остальные значения — неотрицательные числа не больше 1 000 000, `failures` не больше `releases`. Для замены периода `year` и `month` берутся из пути, в теле передаются только метрики.

Ошибки возвращаются в формате `application/problem+json`: `400` со списком `errors` по полям, `401` без входа, `403` без CSRF-токена, `404` для неизвестной команды или периода, `409` при занятом названии команды или существующем периоде.

Пример (продолжение сессии из предыдущего раздела):

```bash
curl -s -b cookies.txt -H "Content-Type: application/json" -H "X-CSRF-TOKEN: $TOKEN" \
  -d '{"name":"Payments","purpose":"Платежи","criticality":"BestEfforts"}' \
  "$BASE/api/v1/teams"
```

### API-токены

Токен выпускается на странице <http://localhost:9090/app/tokens>: имя уникально в пределах пользователя, срок жизни — от 1 до 365 дней (по умолчанию 90). Исходное значение показывается только один раз и не хранится в базе — сохраняются SHA-256-хеш и префикс. Отозванный, истёкший или неизвестный токен сразу перестаёт работать.

| Метод и путь | Назначение | Успех |
| --- | --- | --- |
| `GET /api/v1/tokens` | список токенов с метаданными | `200` |
| `POST /api/v1/tokens` | выпустить токен | `201` + `Location`, токен в теле |
| `DELETE /api/v1/tokens/{id}` | отозвать токен | `204` |

Управление токенами доступно только из сессии и требует CSRF-токен; Bearer для этих путей не принимается. Ответ с новым токеном не кэшируется (`Cache-Control: no-store`).

Запрос с токеном не требует сессии и CSRF:

```bash
TOKEN=mtr_...
curl -s -H "Authorization: Bearer $TOKEN" "$BASE/api/v1/teams"
curl -s -H "Authorization: Bearer $TOKEN" -F "file=@$CSV;type=text/csv" "$BASE/api/v1/reports"
```

Недействительный токен даёт `401` в формате `application/problem+json`; сессия при этом не используется как запасной вариант.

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
| `src/main/java/by/strimka/` | Исходный код: ввод, проверка, домен, метрики, оценка, отчёт, вывод, веб-слой, хранилище пользователей, логирование |
| `src/test/java/` | Тесты с тегами `unit`, `integration`, `e2e` |
| `frontend/` | TypeScript-модули и сборка Vite |
| `config/checkstyle.xml` | Правила стиля |
| `samples/` | Примеры входных файлов и ожидаемый вывод |
| `docs/source-tasks/` | Исходные тексты заданий, только для чтения |
| `openspec/` | Актуальные спецификации и планы изменений |
| `scenarios/` | Сценарии проверки поведения агента и журнал прогонов (данные, зона владельца) |
| `docs/procedures/`, `docs/reference/`, `docs/state/`, `docs/verification/` | Переносимое ядро правил, процедуры и статус |
| `scripts/` | Проверки структуры, сборки и адаптера; прогон сценариев и запись журнала |
| `.opencode/` | Тонкий адаптер OpenCode: права, триггеры и ссылки на процедуры |

## Правила работы

Правила лежат в переносимом ядре: `AGENTS.md`, `docs/reference/conventions.md`, `docs/procedures/`, `docs/state/decisions.md`. Адаптер не дублирует их текст и содержит только ссылки, триггеры и права; права связаны с процедурами идентификаторами `P-...`.

После изменения правил, модели или адаптера владелец прогоняет сценарии по `docs/procedures/scenario-run.md`; результат записывается в `scenarios/log.md`. Стоп-правило: две неудачные попытки — остановиться и спросить человека.

## Статус

Текущее состояние проекта и открытые вопросы — `docs/state/status.md`. Открытых вопросов нет; D-29 закрыт.
