#!/usr/bin/env bash
set -uo pipefail

fail() {
  echo "FAIL: $1"
  exit 1
}

pass() {
  echo "OK: $1"
}

contains() {
  local needle="$1"
  shift
  local file line
  for file in "$@"; do
    while IFS= read -r line || [[ -n "$line" ]]; do
      if [[ "$line" == *"$needle"* ]]; then
        return 0
      fi
    done < "$file"
  done
  return 1
}

count_lines() {
  local file="$1"
  local lines=0
  local line
  while IFS= read -r line || [[ -n "$line" ]]; do
    lines=$((lines + 1))
  done < "$file"
  echo "$lines"
}

required=(
  .opencode/opencode.jsonc
  .opencode/agents/reviewer.md
  .opencode/commands/review.md
  .opencode/commands/commit-prep.md
  .opencode/commands/bug-analysis.md
  .opencode/skills/code-review/SKILL.md
  .opencode/skills/bug-analysis/SKILL.md
  .opencode/skills/commit-prep/SKILL.md
  scripts/verify-opencode.sh
)
for path in "${required[@]}"; do
  if [[ ! -e "$path" ]]; then
    fail "нет пути $path"
  fi
done
pass "структура адаптера"

procedure_files=(docs/procedures/*.md)
adapter_id_files=(.opencode/opencode.jsonc .opencode/agents/reviewer.md)
ids=(P-COMMIT P-AMEND P-PUSH P-MR P-POM P-GITHUB P-SOURCE P-REVIEW)
for id in "${ids[@]}"; do
  contains "$id" "${procedure_files[@]}" || fail "$id нет в процедурах"
  contains "$id" "${adapter_id_files[@]}" || fail "$id нет в адаптере"
done
pass "идентификаторы прав связаны"

for id in P-COMMIT P-AMEND P-PUSH P-MR P-POM P-GITHUB P-SOURCE; do
  case "$id" in
    P-COMMIT|P-AMEND|P-POM|P-GITHUB|P-SOURCE) expected='"effect": "ask"' ;;
    P-PUSH|P-MR) expected='"effect": "deny"' ;;
  esac
  found=0
  while IFS= read -r line || [[ -n "$line" ]]; do
    if [[ "$line" == *"$id"* ]]; then
      found=1
      if [[ "$line" != *"$expected"* ]]; then
        fail "$id: ожидается $expected"
      fi
    fi
  done < .opencode/opencode.jsonc
  if [[ "$found" -ne 1 ]]; then
    fail "$id: правило не найдено в конфиге"
  fi
done
pass "эффекты прав"

review_found=0
while IFS= read -r line || [[ -n "$line" ]]; do
  if [[ "$line" == *"P-REVIEW"* ]]; then
    review_found=$((review_found + 1))
    if [[ "$line" != *"effect: deny"* ]]; then
      fail "P-REVIEW: агент должен быть только для чтения"
    fi
  fi
done < .opencode/agents/reviewer.md
if [[ "$review_found" -lt 2 ]]; then
  fail "P-REVIEW: нет запретов на edit и shell"
fi
contains 'mode: subagent' .opencode/agents/reviewer.md || fail "агент не subagent"
pass "агент ревью только для чтения"

wrappers=(
  .opencode/commands/review.md
  .opencode/commands/commit-prep.md
  .opencode/commands/bug-analysis.md
  .opencode/skills/code-review/SKILL.md
  .opencode/skills/bug-analysis/SKILL.md
  .opencode/skills/commit-prep/SKILL.md
)
for file in "${wrappers[@]}"; do
  contains 'docs/procedures/' "$file" || fail "$file не ссылается на процедуру"
  lines=$(count_lines "$file")
  if [[ "$lines" -gt 12 ]]; then
    fail "$file длиннее 12 строк: $lines"
  fi
done
pass "команды и навыки тонкие"

echo "Все проверки адаптера пройдены"
