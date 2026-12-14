#!/usr/bin/env bash
# Smoke-проверка docker-compose: доступность, вход, API-токен и Bearer-доступ.
# По умолчанию проверяет уже запущенный стенд. С --up сам собирает, поднимает
# и после проверки удаляет контейнеры вместе с томом.
set -uo pipefail

ROOT="$(cd "${BASH_SOURCE[0]%/*}/.." && pwd -W 2>/dev/null || pwd)"
BASE_URL="${BASE_URL:-http://localhost:9090}"
WAIT_SECONDS="${WAIT_SECONDS:-240}"
LOG_DIR="$ROOT/target/docker-smoke"
TMP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/docker-smoke.XXXXXX")" || exit 1
COOKIE_JAR="$TMP_DIR/cookies.txt"
UP=0

for arg in "$@"; do
    case "$arg" in
        --up) UP=1 ;;
        -h|--help)
            echo "Использование: scripts/docker-smoke.sh [--up]"
            echo "  --up  собрать и поднять compose, затем удалить стенд и том"
            exit 0
            ;;
        *) echo "Неизвестный параметр: $arg" >&2; exit 2 ;;
    esac
done

compose() {
    (cd "$ROOT" && docker compose "$@")
}

cleanup() {
    local rc=$?
    if (( UP )); then
        mkdir -p "$LOG_DIR"
        if (( rc != 0 )); then
            compose logs --no-color > "$LOG_DIR/compose.log" 2>&1 || true
        fi
        compose down -v --remove-orphans > /dev/null 2>&1 || true
    fi
    rm -rf "$TMP_DIR"
    if (( rc != 0 )); then
        echo "FAIL: код $rc. Логи: $LOG_DIR/compose.log" >&2
    fi
}
trap cleanup EXIT

fail() {
    echo "FAIL: $1" >&2
    exit 1
}

csrf() {
    local path="$1" token
    token=$(curl -fsS -b "$COOKIE_JAR" -c "$COOKIE_JAR" "$BASE_URL$path" 2>/dev/null \
        | grep -o 'name="_csrf" value="[^"]*"' | head -n 1 | sed 's/.*value="//; s/"$//')
    [[ -n "$token" ]] || fail "на странице $path нет CSRF-токена"
    printf '%s' "$token"
}

status() {
    curl -s -o /dev/null -w '%{http_code}' --max-time 10 -b "$COOKIE_JAR" -c "$COOKIE_JAR" "$@"
}

status_anon() {
    curl -s -o /dev/null -w '%{http_code}' --max-time 10 "$@"
}

wait_for_health() {
    local deadline=$((SECONDS + WAIT_SECONDS)) code
    while (( SECONDS < deadline )); do
        code=$(status "$BASE_URL/api/v1/health" || true)
        if [[ "$code" == "200" ]]; then
            return 0
        fi
        sleep 2
    done
    fail "сервис $BASE_URL/api/v1/health не ответил 200 за $WAIT_SECONDS с (последний код: ${code:-нет ответа})"
}

echo "1/7 Сборка и запуск"
if (( UP )); then
    compose up -d --build || fail "docker compose up"
fi

echo "2/7 Ожидание здоровья: $BASE_URL/api/v1/health"
wait_for_health
health_body=$(curl -fsS --max-time 10 "$BASE_URL/api/v1/health") || fail "GET /api/v1/health"
[[ "$health_body" == *'"status":"UP"'* || "$health_body" == *'"status": "UP"'* ]] \
    || fail "health не вернул UP: $health_body"

echo "3/7 Открытые страницы и запрет без входа"
[[ "$(status "$BASE_URL/login")" == "200" ]] || fail "GET /login не 200"
# Без CSRF запрос отклоняется фильтром с 403, поэтому гостю выдаётся токен
# со страницы входа: тогда проверка доступа возвращает ожидаемый 401.
guest_csrf=$(csrf /login)
[[ "$(status -X POST -H "X-CSRF-TOKEN: $guest_csrf" "$BASE_URL/api/v1/reports")" == "401" ]] \
    || fail "POST /api/v1/reports без входа не 401"

echo "4/7 Регистрация и вход"
username="smoke_$(date +%s)_$RANDOM"
password="password1"
register_csrf=$(csrf /register)
register_code=$(status -X POST "$BASE_URL/register" \
    --data-urlencode "_csrf=$register_csrf" \
    --data-urlencode "username=$username" \
    --data-urlencode "email=" \
    --data-urlencode "password=$password" \
    --data-urlencode "confirmation=$password")
[[ "$register_code" == "302" ]] || fail "регистрация вернула $register_code, ожидался 302"

login_csrf=$(csrf /login)
login_code=$(status -X POST "$BASE_URL/login" \
    --data-urlencode "_csrf=$login_csrf" \
    --data-urlencode "username=$username" \
    --data-urlencode "password=$password")
[[ "$login_code" == "302" ]] || fail "вход вернул $login_code, ожидался 302"
[[ "$(status "$BASE_URL/app")" == "200" ]] || fail "кабинет /app недоступен после входа"

echo "5/7 Выпуск API-токена"
app_csrf=$(csrf /app)
token_response=$(curl -sS -b "$COOKIE_JAR" -c "$COOKIE_JAR" \
    -w $'\n%{http_code}' \
    -H "X-CSRF-TOKEN: $app_csrf" \
    -H "Content-Type: application/json" \
    --data '{"name":"docker-smoke","ttlDays":1}' \
    "$BASE_URL/api/v1/tokens") || fail "POST /api/v1/tokens"
token_code=${token_response##*$'\n'}
token_body=${token_response%$'\n'*}
[[ "$token_code" == "201" ]] || fail "выпуск токена вернул $token_code: $token_body"
api_token=$(printf '%s' "$token_body" \
    | sed -n 's/.*"token"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p')
[[ -n "$api_token" ]] || fail "в ответе нет токена: $token_body"

echo "6/7 Bearer-доступ к командам"
[[ "$(status -H "Authorization: Bearer $api_token" "$BASE_URL/api/v1/teams")" == "200" ]] \
    || fail "GET /api/v1/teams с Bearer не 200"
[[ "$(status_anon "$BASE_URL/api/v1/teams")" == "401" ]] \
    || fail "GET /api/v1/teams без Bearer не 401"

echo "7/7 Готово: smoke-проверка пройдена (пользователь $username)"
