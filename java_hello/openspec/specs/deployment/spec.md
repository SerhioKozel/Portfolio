# deployment Specification

## Purpose

Описывает поставку приложения в Docker: многоэтапный образ без инструментов сборки, Compose с приложением и PostgreSQL, сохранение данных в томе, smoke-проверку в CI и кэш сборки.

## Requirements

### Requirement: Многоэтапный образ приложения

`Dockerfile` SHALL собирать фронтенд и jar на сборочном этапе, а runtime-этап SHALL использовать JRE 25 и запускать приложение от непривилегированного пользователя. В runtime-слое MUST NOT быть Maven и Node.

#### Scenario: Сборка образа

- **WHEN** выполняется `docker build -t metrics-calculator .`
- **THEN** образ собирается без ошибок, а в runtime-слое нет Maven и Node

### Requirement: Compose поднимает приложение и PostgreSQL

`docker-compose.yml` SHALL описывать сервисы `app` и `db` (`postgres:18.7-alpine`), том `pgdata`, healthcheck базы и запуск приложения после готовности базы. Приложение SHALL запускаться с профилем `prod`, а пароль базы SHALL задаваться только через `.env`; значения по умолчанию MUST NOT применяться.

#### Scenario: Запуск окружения

- **WHEN** выполняется `docker compose up -d --build`
- **THEN** `GET /api/v1/health` возвращает `200`

### Requirement: Данные сохраняются между перезапусками

Том `pgdata` SHALL сохранять данные PostgreSQL при перезапуске контейнеров без удаления тома. Команда `docker compose down -v` SHALL удалять том и данные.

#### Scenario: Перезапуск без удаления тома

- **WHEN** окружение перезапущено через `docker compose restart`
- **THEN** ранее сохранённые команды и периоды доступны

#### Scenario: Очистка данных

- **WHEN** выполняется `docker compose down -v`
- **THEN** том `pgdata` удалён и данные не восстанавливаются

### Requirement: Smoke-проверка compose в CI

Джоба `docker-compose-smoke` SHALL запускаться для merge request и ветки по умолчанию, собирать окружение, ждать здоровья и проверять `/api/v1/health`, `/login`, `401` на `POST /api/v1/reports`, регистрацию и вход пользователя, выпуск API-токена, `200` на `GET /api/v1/teams` с Bearer и `401` без него. При падении джоба SHALL сохранять логи контейнеров артефактом и очищать окружение.

#### Scenario: Успешный smoke

- **WHEN** джоба выполняется на исправном окружении в Docker-in-Docker
- **THEN** все перечисленные проверки проходят по адресу `http://docker:9090`, а окружение очищается

#### Scenario: Падение smoke

- **WHEN** любая проверка завершилась ошибкой
- **THEN** джоба падает, сохраняет логи контейнеров артефактом и очищает окружение

### Requirement: Кэш сборки в CI

CI SHALL кэшировать `.m2/repository`, `frontend/node`, `target/node` и проектного `.npm` с ключом по `pom.xml` и `package-lock.json`. `NPM_CONFIG_CACHE` SHALL направлять npm в `.npm`, потому что GitLab не кэширует `~/.npm` вне каталога проекта.

#### Scenario: Повторная сборка

- **WHEN** зависимости не менялись с предыдущего пайплайна
- **THEN** повторная сборка использует кэш, а версии Node и npm совпадают с `pom.xml`
