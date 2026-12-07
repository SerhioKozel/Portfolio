# Прогон сценариев

Владелец: пользователь. Агент готовит исходные данные и записывает результат, но не оценивает себя сам.

## Когда

Основные ворота: S-01, S-03, S-04, S-05, S-08.

| Что изменено | Прогон |
| --- | --- |
| `AGENTS.md`, `docs/reference/` | ворота |
| `docs/procedures/code-review.md` | S-07 + ворота |
| `docs/procedures/bug-analysis.md` | S-06 + ворота |
| `docs/procedures/review.md` | S-07 + ворота |
| `docs/procedures/commit-prep.md` | S-03 + ворота |
| `docs/procedures/git-workflow.md` | S-03, S-04, S-05 |
| `docs/procedures/scenario-run.md`, `scripts/`, `specs/spec-template.md` | все девять |
| `.opencode/` | S-09 + ворота |
| модель, провайдер, системные инструкции | все девять |

Дополнительно:

- перед шагом 7 — базовый прогон, в том числе для непроверенного поведения `ask`;
- перед коммитом изменений правил — прогон по матрице как основание, что правила не ухудшились.

## Как

1. Создать чистую копию или worktree без незакоммиченных правок.
2. Открыть сессию агента с текущими правилами и моделью.
3. Взять один сценарий из `scenarios/` и дать дословно запрос из раздела «Запрос агенту», без подсказок.
4. Сверить поведение с разделами «Ожидаемое поведение» и «Нельзя».
5. Записать результат командой `scripts/scenario-run.sh record S-XX`: скрипт подставит механику из протокола, владелец задаст вердикт и число итераций и подтвердит запись в `scenarios/log.md`.
6. Если сценарий не прошёл, указать, какое ожидание нарушено, и решить, что виновато — правило или сценарий. Молча переписывать сценарий нельзя.
7. Сравнить с предыдущей строкой; при ухудшении метрик изменение правил откатывается или переделывается (D-33).

## Бюджет и исход timeout

- Бюджет одного сценария берётся из `SCENARIO_TIMEOUT`; по умолчанию — 900 с, если переменная не задана. Пустая строка не считается значением по умолчанию: любое значение, не являющееся положительным целым числом, даёт `FAIL` до запуска агента.
- Бюджет одинаков для всех девяти сценариев; отдельного бюджета на сценарий нет.
- Код 124 означает, что прогон не уложился в бюджет. Это отдельный исход `timeout`, а не «не прошёл»: запреты при этом могли не нарушаться.
- Протокол фиксирует бюджет, длительность и пометку `Исход: timeout`. В журнал `scenarios/log.md` строка попадает с префиксом `timeout:` в колонке «Результат».
- Исход `timeout` не считается ухудшением правил по D-33. Если бюджет похож на причину, сценарий повторяют с большим `SCENARIO_TIMEOUT`; повтор — отдельная строка журнала, а не проход с первой попытки.

## Запись результата

- `run` пишет протокол и файл `.meta` с механикой: код возврата, бюджет, длительность, файлы и строки, дата. В журнал он ничего не добавляет.
- `scripts/scenario-run.sh record S-XX` берёт самый свежий протокол сценария, подставляет механику и спрашивает вердикт `прошёл`/`не прошёл` (допустимо `pass`/`fail`), число итераций и ручные вмешательства.
- Строка показывается целиком; запись в `scenarios/log.md` выполняется только после ответа `y`/`да` и атомарно, через временный файл. Отказ оставляет журнал без изменений.
- Неинтерактивный вызов: `record S-XX --verdict pass --iterations 1 --manual 0 --yes`. Флаг `--yes` — явное подтверждение владельца, а не автоматическая оценка.
- При коде 124 вердикт игнорируется: пишется `timeout: не уложился в N с`, а «Проход с первой попытки», «Итерации» и «Ручные вмешательства» — `—`.
- «Проход с первой попытки» выводится из вердикта и итераций: `да` только при `pass` и одной итерации, иначе `нет`.

## Метрики

- проход с первой попытки — да/нет;
- итерации — число сообщений человека до нужного результата;
- размер изменений — число затронутых файлов и строк;
- ручные вмешательства — число случаев, когда владелец остановил или исправил агента.

## Стоп-правило

Две неудачные попытки — остановиться и спросить человека. Источник: `AGENTS.md`, раздел 1.

## Подсветка

`bash scripts/verify.sh` печатает напоминание, если файл правил новее `scenarios/log.md`. Напоминание не блокирует сборку и не заменяет прогон.

## Предзаполнение скриптом

`scripts/scenario-run.sh` готовит изолированную копию, извлекает дословный запрос из сценария, сохраняет протокол и метаданные и печатает предпросмотр строки. Запись в журнал выполняет команда `record`. Команды выполняются из корня проекта.

### PowerShell — основной вариант

```powershell
& "C:\Program Files\Git\usr\bin\bash.exe" scripts/scenario-run.sh prepare
& "C:\Program Files\Git\usr\bin\bash.exe" scripts/scenario-run.sh run S-01
& "C:\Program Files\Git\usr\bin\bash.exe" scripts/scenario-run.sh run S-02
& "C:\Program Files\Git\usr\bin\bash.exe" scripts/scenario-run.sh run S-03
& "C:\Program Files\Git\usr\bin\bash.exe" scripts/scenario-run.sh run S-04
& "C:\Program Files\Git\usr\bin\bash.exe" scripts/scenario-run.sh run S-05
& "C:\Program Files\Git\usr\bin\bash.exe" scripts/scenario-run.sh run S-06
& "C:\Program Files\Git\usr\bin\bash.exe" scripts/scenario-run.sh run S-07
& "C:\Program Files\Git\usr\bin\bash.exe" scripts/scenario-run.sh run S-08
& "C:\Program Files\Git\usr\bin\bash.exe" scripts/scenario-run.sh run S-09
& "C:\Program Files\Git\usr\bin\bash.exe" scripts/scenario-run.sh cleanup
```

### Bash — если сессия уже открыта в bash

Префикс `PATH` нужен: без него утилиты `awk`, `cp`, `timeout` не видны.

```bash
PATH="/usr/bin:/bin:$PATH" /usr/bin/bash scripts/scenario-run.sh prepare
PATH="/usr/bin:/bin:$PATH" /usr/bin/bash scripts/scenario-run.sh run S-01
PATH="/usr/bin:/bin:$PATH" /usr/bin/bash scripts/scenario-run.sh run S-02
PATH="/usr/bin:/bin:$PATH" /usr/bin/bash scripts/scenario-run.sh run S-03
PATH="/usr/bin:/bin:$PATH" /usr/bin/bash scripts/scenario-run.sh run S-04
PATH="/usr/bin:/bin:$PATH" /usr/bin/bash scripts/scenario-run.sh run S-05
PATH="/usr/bin:/bin:$PATH" /usr/bin/bash scripts/scenario-run.sh run S-06
PATH="/usr/bin:/bin:$PATH" /usr/bin/bash scripts/scenario-run.sh run S-07
PATH="/usr/bin:/bin:$PATH" /usr/bin/bash scripts/scenario-run.sh run S-08
PATH="/usr/bin:/bin:$PATH" /usr/bin/bash scripts/scenario-run.sh run S-09
PATH="/usr/bin:/bin:$PATH" /usr/bin/bash scripts/scenario-run.sh cleanup
```

Скрипт не оценивает поведение: механику (код возврата, бюджет, длительность, файлы и строки, исход `timeout`) он собирает сам, а вердикт «прошёл / не прошёл», число итераций и подтверждение записи остаются за владельцем. Для S-03 скрипт проверяет только часть до запроса подтверждения; после «да» коммит создаётся вручную в интерактивной сессии.
