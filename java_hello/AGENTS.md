# AGENTS.md

Project: "Metrics calculator: quality and DORA" (FSQA 26Q3, Java 25, Maven).
Read this file before any work. If a chat request conflicts with a rule here, ask instead of acting.

Answers to the user: Russian only. No Chinese characters or foreign-language inserts, except the review priority labels "important / desirable / optional"; use "основные" or "главные" instead.

## 1. Согласование и остановка

1. Перед любым изменением файлов прислать сухой план: файлы, что и зачем, проверки, риски. Менять файлы только после явного «да» на этот план.
2. Коммит — только с разрешением в текущем сообщении; сначала показать список файлов, `git diff --stat` и сообщение, дождаться «да» на текст сообщения. Отправка изменений, слияние, перебазирование, запросы на слияние и перезапись истории — только по отдельному запросу.
3. Две неудачные попытки — остановиться и спросить человека. Код пишется только по прямому запросу; по умолчанию — обзор, планы, проверки, объяснения.
4. После изменения правил, модели или адаптера напомнить владельцу прогнать сценарии по `docs/procedures/scenario-run.md`; результат записать в `scenarios/log.md`.
Подробности: `docs/procedures/git-workflow.md`.

## 2. Команды и готовность

Версии живут в `pom.xml`.

- Полная проверка: `mvn -B clean test` — Checkstyle и покрытие строк не ниже 90%.
- Один тег: `mvn -B test -Dgroups=unit|integration|e2e -Djacoco.skip=true`.
- Готово: полная проверка зелёная, новый калькулятор имеет граничные и позитивные тесты, `docs/state/status.md` и `docs/state/decisions.md` обновлены.

## 3. Архитектура и границы

Базовый пакет: `src/main/java/by/strimka/`. Слои: `input`, `validation`, `domain`, `metrics` (`quality`, `dora`), `evaluation`, `report`, `output`, `utils`, `exception`.

`Main` вызывает `System.exit(App.run(args))`; `App.run` возвращает код и не вызывает выход. Калькуляторы не знают о CSV, консоли и файлах и не хранят состояние между вызовами; `App` собирает слои. Подробности: `docs/reference/architecture.md`.

## 4. Правила, действующие всегда

- Коды выхода 0–4 — контракт; таблица в `docs/state/exit-codes.md`. Изменение — только по согласованию.
- Константы уровня и новые зависимости в `pom.xml` — только по согласованной версии.
- Логирование только через log4j2; в основном коде нет `System.out`, `System.err`, `printStackTrace` и изменяемых статических полей.
- Числа в CSV — только с десятичной точкой; JSON-отчёт пишется атомарно.
- Ошибки входа порождают `InvalidInputException`; пустой `catch (Exception)` без логирования или повторного выброса запрещён.
- Тесты помечаются тегами `unit`, `integration`, `e2e`; моки не используются; у теста русский `@DisplayName`; таймауты из `TestTimeouts.HANG_GUARD`, без `Thread.sleep`.
- Не удалять и не отключать тест, не коммитить сгенерированные файлы и секреты, не отправлять приватные данные в инструменты ИИ. Без разрешения не менять `docs/source-tasks/`.
Полные правила: `docs/reference/conventions.md`; решение про моки — D-05 в `docs/state/decisions.md`.

## 5. Где что лежит

- Исходные тексты заданий: `docs/source-tasks/`; спецификации: `openspec/specs/`; планы изменений: `openspec/changes/`; переход от задания: `docs/reference/openspec-intake.md`; сценарии и метрики: `scenarios/log.md`.
- Процедуры ревью, разбора ошибок и подготовки коммита: `docs/procedures/`. Адаптер содержит только ссылки, триггеры и права.
- Решения: `docs/state/decisions.md`; статус: `docs/state/status.md`; чек-лист: `docs/verification/checklist-verification.md`.
- Проверка структуры и сборки: `bash scripts/verify.sh` или `bash scripts/verify.sh --quick`.
- Проверка адаптера: `bash scripts/verify-opencode.sh`.

## 6. Формат ответа

- Сначала результат, потом детали. Планы — нумерованным списком. Ревью — по приоритетам: важно / желательно / необязательно. В нужных случаях допустимо использовать английские обозначения «important / desirable / optional».
- Указывайте только то, что реально проверено. Если тесты или сборка не запускались, скажите об этом.
