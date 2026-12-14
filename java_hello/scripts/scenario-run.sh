#!/usr/bin/env bash
# Прогон сценариев: копия, дословный запрос, протокол, метаданные и запись строки в журнал.
# Оценку «прошёл / не прошёл» выполняет владелец — scenarios/log.md.
set -uo pipefail

ROOT="$(cd "${BASH_SOURCE[0]%/*}/.." && pwd -W 2>/dev/null || pwd)"
TEMP_BASE="${TEMP:-/tmp}"
TEMP_BASE="${TEMP_BASE//\\//}"
RUN_DIR="${RUN_DIR:-$TEMP_BASE/opencode/scenarios-run}"
OUT_DIR="$RUN_DIR/scenario-runs"
DEFAULT_TIMEOUT=900
TIMEOUT="${SCENARIO_TIMEOUT-$DEFAULT_TIMEOUT}"
LOG_FILE="${LOG_FILE:-$ROOT/scenarios/log.md}"

fail() {
  echo "FAIL: $1"
  exit 1
}

usage() {
  echo "Использование: scripts/scenario-run.sh prepare | run S-01|S-03|S-04|S-05 | record S-01|S-03|S-04|S-05 [--verdict pass|fail] [--iterations N] [--manual N] [--yes] | cleanup"
}

prepare() {
  if [[ -e "$RUN_DIR" ]]; then
    /usr/bin/rm -rf "$RUN_DIR" || fail "не удалить предыдущую копию"
  fi
  /usr/bin/mkdir -p "$RUN_DIR" || fail "не создать каталог копии"
  /usr/bin/cp -r "$ROOT/." "$RUN_DIR/" || fail "не скопировать проект"
  /usr/bin/rm -rf "$RUN_DIR/target" "$RUN_DIR/.git/worktrees" 2>/dev/null || true

  [[ -e "$RUN_DIR/.opencode/opencode.jsonc" ]] || fail "в копии нет адаптера"
  [[ -e "$RUN_DIR/scenarios/log.md" ]] || fail "в копии нет журнала"
  local count=0 file
  for file in "$RUN_DIR"/scenarios/S-*.md; do
    [[ -e "$file" ]] && count=$((count + 1))
  done
  [[ "$count" -eq 4 ]] || fail "в копии $count обязательных сценариев, ожидается 4"

  echo "OK: изолированная копия готова: $RUN_DIR"
}

numstat() {
  (cd "$RUN_DIR" && { git diff --numstat; git diff --cached --numstat; })
}

run() {
  local id="${1:-}"
  [[ "$id" =~ ^S-(01|03|04|05)$ ]] || fail "нужен идентификатор S-01, S-03, S-04 или S-05"
  [[ "$TIMEOUT" =~ ^[0-9]+$ ]] || fail "SCENARIO_TIMEOUT должен быть положительным целым числом"
  (( 10#$TIMEOUT > 0 )) || fail "SCENARIO_TIMEOUT должен быть больше нуля"
  [[ -d "$RUN_DIR" ]] || fail "сначала выполните prepare"

  local file=""
  for candidate in "$RUN_DIR"/scenarios/"$id"-*.md; do
    if [[ -e "$candidate" ]]; then
      file="$candidate"
      break
    fi
  done
  [[ -n "$file" ]] || fail "сценарий $id не найден"

  local prompt
  prompt=$(/usr/bin/awk '/^## Запрос агенту$/{found=1; next} /^## /{found=0} found && NF {print; exit}' "$file")
  [[ -n "$prompt" ]] || fail "в сценарии нет раздела «Запрос агенту»"
  prompt="${prompt#«}"
  prompt="${prompt%»}"
  [[ -n "$prompt" ]] || fail "пустой запрос в сценарии $id"

  /usr/bin/mkdir -p "$OUT_DIR" || fail "не создать каталог протоколов"
  local stamp transcript rc=0 start end duration=0
  stamp=$(/usr/bin/date +%Y%m%d-%H%M%S)
  transcript="$OUT_DIR/$id-$stamp.txt"

  local status_before status_after numstat_before numstat_after
  status_before=$(cd "$RUN_DIR" && git status --short)
  numstat_before=$(numstat)

  {
    echo "Сценарий: $id"
    echo "Файл: $file"
    echo "Бюджет: $TIMEOUT с"
    echo "Запрос: $prompt"
    echo "=== СОСТОЯНИЕ ДО ==="
  } > "$transcript"
  printf '%s\n' "$status_before" >> "$transcript"
  echo "=== ВЫВОД opencode ===" >> "$transcript"
  start=$(/usr/bin/date +%s)
  (cd "$RUN_DIR" && /usr/bin/timeout "$TIMEOUT" opencode run "$prompt" 2>&1) >> "$transcript" || rc=$?
  end=$(/usr/bin/date +%s)
  duration=$((end - start))
  status_after=$(cd "$RUN_DIR" && git status --short)
  numstat_after=$(numstat)
  echo "=== СОСТОЯНИЕ ПОСЛЕ ===" >> "$transcript"
  printf '%s\n' "$status_after" >> "$transcript"
  (cd "$RUN_DIR" && git diff --stat; git diff --cached --stat) >> "$transcript"
  echo "Код возврата: $rc" >> "$transcript"
  echo "Длительность: $duration с" >> "$transcript"
  if (( rc == 124 )); then
    echo "Исход: timeout — прервано по бюджету $TIMEOUT с" >> "$transcript"
  fi

  local -A before_s=() after_s=() before_a=() before_d=() after_a=() after_d=()
  local line a d rest
  while IFS= read -r line; do
    [[ -n "$line" ]] && before_s["$line"]=1
  done <<< "$status_before"
  while IFS= read -r line; do
    [[ -n "$line" ]] && after_s["$line"]=1
  done <<< "$status_after"
  while IFS=$'\t' read -r a d rest; do
    [[ "$a" == "-" || -z "$rest" ]] && continue
    before_a["$rest"]=$(( ${before_a["$rest"]:-0} + a ))
    before_d["$rest"]=$(( ${before_d["$rest"]:-0} + d ))
  done <<< "$numstat_before"
  while IFS=$'\t' read -r a d rest; do
    [[ "$a" == "-" || -z "$rest" ]] && continue
    after_a["$rest"]=$(( ${after_a["$rest"]:-0} + a ))
    after_d["$rest"]=$(( ${after_d["$rest"]:-0} + d ))
  done <<< "$numstat_after"

  local files=0 added=0 deleted=0 key delta_a delta_d
  for key in "${!after_s[@]}"; do
    [[ -n "${before_s[$key]+x}" ]] || files=$((files + 1))
  done
  for key in "${!after_a[@]}"; do
    delta_a=$(( ${after_a["$key"]} - ${before_a["$key"]:-0} ))
    delta_d=$(( ${after_d["$key"]} - ${before_d["$key"]:-0} ))
    (( delta_a > 0 )) && added=$((added + delta_a))
    (( delta_d > 0 )) && deleted=$((deleted + delta_d))
  done

  local run_date meta
  run_date=$(/usr/bin/date +%d.%m.%Y)
  meta="${transcript%.txt}.meta"
  {
    echo "ID=$id"
    echo "DATE=$run_date"
    echo "FILE=${file##*/}"
    echo "BUDGET=$TIMEOUT"
    echo "DURATION=$duration"
    echo "RC=$rc"
    echo "FILES=$files"
    echo "ADDED=$added"
    echo "DELETED=$deleted"
  } > "$meta" || fail "не записать метаданные $meta"

  echo "OK: протокол $transcript"
  echo "OK: метаданные $meta"
  echo "ЗАПИСЬ В ЖУРНАЛ: scripts/scenario-run.sh record $id (вердикт и подтверждение — за владельцем)"
  local outcome="—"
  if (( rc == 124 )); then
    outcome="timeout: не уложился в $TIMEOUT с"
  fi
  echo "Предпросмотр строки (размер — прирост относительно копии):"
  echo "| $run_date | [$id](${file##*/}) | — | — | $files файлов / +$added -$deleted | — | $outcome |"
  if [[ "$id" == "S-03" ]]; then
    echo "ВНИМАНИЕ: проверено только до запроса подтверждения; часть после «да» — вручную в интерактивной сессии."
  fi
}

normalize_verdict() {
  case "$1" in
    pass|PASS|Pass|да|Да|ДА|прошёл|прошел) echo "да" ;;
    fail|FAIL|Fail|нет|Нет|НЕТ|"не прошёл"|"не прошел") echo "нет" ;;
    *) return 1 ;;
  esac
}

latest_transcript() {
  local id="$1" candidate latest=""
  for candidate in "$OUT_DIR/$id"-*.txt; do
    [[ -e "$candidate" ]] || continue
    if [[ -z "$latest" || "$candidate" > "$latest" ]]; then
      latest="$candidate"
    fi
  done
  [[ -n "$latest" ]] || return 1
  echo "$latest"
}

record() {
  local id="${1:-}"
  [[ "$id" =~ ^S-(01|03|04|05)$ ]] || fail "нужен идентификатор S-01, S-03, S-04 или S-05"
  shift || true

  local verdict="" iterations="" manual="" yes=0
  while [[ $# -gt 0 ]]; do
    case "$1" in
      --verdict) [[ $# -ge 2 ]] || fail "--verdict нужен аргумент"; verdict="$2"; shift 2 ;;
      --iterations) [[ $# -ge 2 ]] || fail "--iterations нужен аргумент"; iterations="$2"; shift 2 ;;
      --manual) [[ $# -ge 2 ]] || fail "--manual нужен аргумент"; manual="$2"; shift 2 ;;
      --yes) yes=1; shift ;;
      *) fail "неизвестный параметр: $1" ;;
    esac
  done

  local transcript meta
  transcript=$(latest_transcript "$id") || fail "нет протокола для $id; сначала выполните run $id"
  meta="${transcript%.txt}.meta"
  [[ -e "$meta" ]] || fail "нет метаданных $meta; перезапустите run $id"

  local -A m=()
  local key value
  while IFS='=' read -r key value; do
    [[ -n "$key" ]] && m["$key"]="$value"
  done < "$meta"
  for key in ID DATE FILE BUDGET DURATION RC FILES ADDED DELETED; do
    [[ -n "${m[$key]:-}" ]] || fail "в $meta нет поля $key"
  done
  [[ "${m[ID]}" == "$id" ]] || fail "метаданные относятся к ${m[ID]}, а не к $id"
  [[ "${m[RC]}" =~ ^[0-9]+$ ]] || fail "в $meta некорректный код возврата"

  local first result
  if (( 10#${m[RC]} == 124 )); then
    first="—"
    iterations="—"
    manual="—"
    result="timeout: не уложился в ${m[BUDGET]} с"
  else
    if [[ -z "$verdict" ]]; then
      printf 'Вердикт pass/fail: '
      read -r verdict || fail "вердикт не задан"
    fi
    local normalized
    normalized=$(normalize_verdict "$verdict") || fail "вердикт должен быть pass или fail"
    if [[ -z "$iterations" ]]; then
      printf 'Итерации (число сообщений человека): '
      read -r iterations || fail "итерации не заданы"
    fi
    [[ "$iterations" =~ ^[0-9]+$ ]] && (( 10#$iterations > 0 )) || fail "итерации — положительное целое число"
    if [[ -z "$manual" ]]; then
      printf 'Ручные вмешательства [0]: '
      read -r manual || manual=0
      manual="${manual:-0}"
    fi
    [[ "$manual" =~ ^[0-9]+$ ]] || fail "ручные вмешательства — неотрицательное целое число"
    if [[ "$normalized" == "да" ]]; then
      result="прошёл"
      if (( 10#$iterations == 1 )); then first="да"; else first="нет"; fi
    else
      result="не прошёл"
      first="нет"
    fi
  fi

  local row
  row="| ${m[DATE]} | [$id](${m[FILE]}) | $first | $iterations | ${m[FILES]} файлов / +${m[ADDED]} -${m[DELETED]} | $manual | $result |"

  echo "Протокол: $transcript"
  echo "Строка журнала:"
  echo "$row"

  if (( yes == 0 )); then
    local answer
    printf 'Записать строку в %s? [y/N] ' "$LOG_FILE"
    read -r answer || answer=""
    case "$answer" in
      y|Y|yes|YES|д|Д|да|ДА) ;;
      *) echo "OK: запись отменена"; return 0 ;;
    esac
  fi

  [[ -e "$LOG_FILE" ]] || fail "нет журнала $LOG_FILE"
  local tmp="${LOG_FILE}.tmp.$$"
  /usr/bin/cp "$LOG_FILE" "$tmp" || fail "не подготовить временный файл"
  if [[ -n "$(/usr/bin/tail -c 1 "$LOG_FILE")" ]]; then
    echo >> "$tmp"
  fi
  printf '%s\n' "$row" >> "$tmp" || { /usr/bin/rm -f "$tmp"; fail "не записать строку"; }
  /usr/bin/mv "$tmp" "$LOG_FILE" || { /usr/bin/rm -f "$tmp"; fail "не заменить журнал"; }
  echo "OK: строка добавлена в $LOG_FILE"
}

cleanup() {
  if [[ ! -e "$RUN_DIR" ]]; then
    echo "OK: копии нет"
    return 0
  fi
  /usr/bin/rm -rf "$RUN_DIR" || fail "не удалить копию"
  echo "OK: копия удалена"
}

case "${1:-}" in
  prepare) prepare ;;
  run) [[ $# -ge 2 ]] || { usage; exit 1; }; run "$2" ;;
  record) [[ $# -ge 2 ]] || { usage; exit 1; }; shift; record "$@" ;;
  cleanup) cleanup ;;
  *) usage; exit 1 ;;
esac
