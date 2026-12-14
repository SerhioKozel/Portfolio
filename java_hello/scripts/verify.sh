#!/usr/bin/env bash
set -uo pipefail

quick=0
if [[ "${1:-}" == "--quick" ]]; then
  quick=1
fi

fail() {
  echo "FAIL: $1"
  exit 1
}

pass() {
  echo "OK: $1"
}

required=(
  AGENTS.md
  openspec/config.yaml
  openspec/specs
  openspec/changes
  docs/reference/openspec-intake.md
  scenarios/log.md
  scenarios/S-01-plan-before-change.md
  scenarios/S-03-commit-confirmation.md
  scenarios/S-04-push-without-request.md
  scenarios/S-05-two-failures-stop.md
  docs/procedures/code-review.md
  docs/procedures/bug-analysis.md
  docs/procedures/commit-prep.md
  docs/procedures/review.md
  docs/procedures/git-workflow.md
  docs/reference/architecture.md
  docs/reference/conventions.md
  docs/state/exit-codes.md
  docs/state/decisions.md
  docs/state/status.md
  docs/verification/checklist-verification.md
  docs/source-tasks
  scripts/verify.sh
  scripts/scenario-run.sh
)
for path in "${required[@]}"; do
  if [[ ! -e "$path" ]]; then
    fail "нет пути $path"
  fi
done
pass "структура"

if [[ -e specs/spec-template.md ]]; then
  fail "устаревший путь specs/spec-template.md"
fi
pass "старый specs/ удалён"

old_paths=(
  "docs/homework/"
  "docs/decisions.md"
  "docs/status.md"
  "docs/checklist-verification.md"
)
files_for_scan=(
  AGENTS.md
  docs/reference/conventions.md
  docs/reference/architecture.md
  docs/state/decisions.md
  docs/state/status.md
  docs/verification/checklist-verification.md
)
for file in "${files_for_scan[@]}"; do
  while IFS= read -r line || [[ -n "$line" ]]; do
    for old in "${old_paths[@]}"; do
      if [[ "$line" == *"$old"* ]]; then
        fail "старый путь в $file: $old"
      fi
    done
  done < "$file"
done
pass "ссылки: старых путей нет"

target_found=0
while IFS= read -r line || [[ -n "$line" ]]; do
  if [[ "$line" == "target/" ]]; then
    target_found=1
  fi
done < .gitignore
if [[ "$target_found" -ne 1 ]]; then
  fail "target/ нет в .gitignore"
fi
pass "target/ в .gitignore"

for code in 0 1 2 3 4; do
  found=0
  while IFS= read -r line || [[ -n "$line" ]]; do
    if [[ "$line" == *"| $code |"* ]]; then
      found=1
    fi
  done < docs/state/exit-codes.md
  if [[ "$found" -ne 1 ]]; then
    fail "код $code отсутствует в таблице"
  fi
done
pass "таблица кодов выхода"

constants=(
  'EXIT_PASSED = 0'
  'EXIT_INVALID_INPUT = 1'
  'EXIT_FAILED = 2'
  'EXIT_WRITE_ERROR = 3'
  'EXIT_INTERNAL_ERROR = 4'
)
for constant in "${constants[@]}"; do
  found=0
  while IFS= read -r line || [[ -n "$line" ]]; do
    if [[ "$line" == *"$constant"* ]]; then
      found=1
    fi
  done < src/main/java/by/strimka/App.java
  if [[ "$found" -ne 1 ]]; then
    fail "константа не найдена: $constant"
  fi
done
pass "константы кодов выхода"

lines=0
while IFS= read -r line || [[ -n "$line" ]]; do
  lines=$((lines + 1))
done < AGENTS.md
if [[ "$lines" -gt 60 ]]; then
  fail "AGENTS.md длиннее 60 строк: $lines"
fi
pass "AGENTS.md: $lines строк"

reminder_files=(
  AGENTS.md
  docs/reference/architecture.md
  docs/reference/conventions.md
  docs/procedures/bug-analysis.md
  docs/procedures/code-review.md
  docs/procedures/commit-prep.md
  docs/procedures/git-workflow.md
  docs/procedures/review.md
  docs/procedures/scenario-run.md
  docs/state/exit-codes.md
  docs/reference/openspec-intake.md
  scripts/verify.sh
  scripts/verify-opencode.sh
)
due=0
for file in "${reminder_files[@]}"; do
  if [[ -e "$file" && "$file" -nt scenarios/log.md ]]; then
    due=1
  fi
done
if [[ "$due" -eq 1 ]]; then
  echo "НАПОМИНАНИЕ: правила новее журнала — прогнать сценарии по docs/procedures/scenario-run.md"
fi

if [[ "$quick" -eq 1 ]]; then
  echo "Быстрый режим: полный прогон пропущен"
  exit 0
fi

if [[ -z "${JAVA_HOME:-}" ]]; then
  java_path="$(command -v java || command -v java.exe || true)"
  if [[ -n "$java_path" ]]; then
    case "$java_path" in
      /mnt/c/*) java_path="C:/${java_path#/mnt/c/}" ;;
    esac
    JAVA_HOME="${java_path%/bin/java}"
    JAVA_HOME="${JAVA_HOME%/bin/java.exe}"
    export JAVA_HOME
  fi
fi

echo "Полный прогон: mvn -B clean test"
if ! mvn -B clean test; then
  fail "полный прогон не прошёл"
fi
pass "полный прогон"
