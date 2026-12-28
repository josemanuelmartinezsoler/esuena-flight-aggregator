#!/usr/bin/env bash
set -uo pipefail

PROJECT_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$PROJECT_ROOT" || exit 1

read_http_port_from_env_file() {
    if [ -f .env ]; then
        grep -E '^ESUENA_HTTP_PORT=' .env | tail -n 1 | cut -d '=' -f 2
    fi
}

if [ -z "${ESUENA_HTTP_PORT:-}" ]; then
    ESUENA_HTTP_PORT="$(read_http_port_from_env_file)"
fi
ESUENA_HTTP_PORT="${ESUENA_HTTP_PORT:-8080}"
BASE_URL="http://localhost:${ESUENA_HTTP_PORT}"

INTERNAL_PORTS_THAT_MUST_BE_CLOSED="8081 8082 8090 5432 6379"

LONG_RUNNING_SERVICES="postgres redis mock-providers ingestion-service search-service frontend"

INGESTION_MAXIMUM_ATTEMPTS=6
SECONDS_BETWEEN_INGESTION_ATTEMPTS=12
PAGE_SIZE=20

TEMPORARY_DIRECTORY="$(mktemp -d)"
SSE_CAPTURE_FILE="$TEMPORARY_DIRECTORY/sse-events.txt"
SSE_CURL_PROCESS_ID=""

PASSED_CHECKS=0
FAILED_CHECKS=0

clean_up_on_exit() {
    if [ -n "$SSE_CURL_PROCESS_ID" ]; then
        kill "$SSE_CURL_PROCESS_ID" 2>/dev/null
    fi
    rm -rf "$TEMPORARY_DIRECTORY"
}
trap clean_up_on_exit EXIT

print_section() {
    echo
    echo "== $1"
}

record_pass() {
    PASSED_CHECKS=$((PASSED_CHECKS + 1))
    echo "  [OK]   $1"
}

record_failure() {
    FAILED_CHECKS=$((FAILED_CHECKS + 1))
    echo "  [FAIL] $1"
}

http_status_of() {
    curl --silent --output /dev/null --write-out '%{http_code}' --max-time 10 "$@"
}

save_response_and_print_status() {
    response_file="$1"
    shift
    curl --silent --output "$response_file" --write-out '%{http_code}' --max-time 10 "$@"
}

check_required_tools() {
    for required_tool in curl jq docker; do
        if ! command -v "$required_tool" > /dev/null 2>&1; then
            echo "Missing tool '$required_tool'. Install it and try again."
            exit 1
        fi
    done
}

health_status_of_service() {
    container_id="$(docker compose ps --all --quiet "$1")"
    if [ -z "$container_id" ]; then
        echo "missing"
        return
    fi
    docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' "$container_id"
}

check_all_services_are_healthy() {
    print_section "1. Service health"
    for service_name in $LONG_RUNNING_SERVICES; do
        service_health="$(health_status_of_service "$service_name")"
        if [ "$service_health" = "healthy" ]; then
            record_pass "$service_name is healthy"
        else
            record_failure "$service_name is '$service_health' (expected: healthy)"
        fi
    done

    nginx_status="$(http_status_of "$BASE_URL/healthz")"
    if [ "$nginx_status" = "200" ]; then
        record_pass "nginx answers at $BASE_URL/healthz"
    else
        record_failure "nginx does not answer at $BASE_URL/healthz (HTTP $nginx_status)"
    fi

    dashboard_status="$(http_status_of "$BASE_URL/")"
    if [ "$dashboard_status" = "200" ]; then
        record_pass "the dashboard is served at $BASE_URL/"
    else
        record_failure "the dashboard is not served at $BASE_URL/ (HTTP $dashboard_status)"
    fi
}

start_listening_to_live_events() {
    curl --silent --no-buffer --max-time 90 "$BASE_URL/api/events" > "$SSE_CAPTURE_FILE" 2>/dev/null &
    SSE_CURL_PROCESS_ID=$!
    sleep 1
}

INGESTION_RESPONSE_FILE="$TEMPORARY_DIRECTORY/ingestion-response.json"

post_ingestion_through_nginx() {
    curl --silent --output "$INGESTION_RESPONSE_FILE" --write-out '%{http_code}' --max-time 70 \
        --request POST "$BASE_URL/api/ingestions"
}

check_manual_ingestion_through_nginx() {
    print_section "2. Manual ingestion via nginx (POST /api/ingestions)"
    ingestion_status="000"
    for attempt_number in $(seq 1 "$INGESTION_MAXIMUM_ATTEMPTS"); do
        ingestion_status="$(post_ingestion_through_nginx)"
        if [ "$ingestion_status" != "409" ] && [ "$ingestion_status" != "429" ]; then
            break
        fi
        echo "  ...  attempt $attempt_number: HTTP $ingestion_status (an ingestion is already running or the nginx limit); waiting ${SECONDS_BETWEEN_INGESTION_ATTEMPTS}s"
        sleep "$SECONDS_BETWEEN_INGESTION_ATTEMPTS"
    done

    if [ "$ingestion_status" != "200" ]; then
        record_failure "POST /api/ingestions returned HTTP $ingestion_status (expected: 200)"
        return
    fi

    ingestion_outcome="$(jq -r '.outcome' "$INGESTION_RESPONSE_FILE")"
    itineraries_stored="$(jq -r '.itinerariesStored' "$INGESTION_RESPONSE_FILE")"
    provider_summary="$(jq -r '[.providers[] | "\(.provider)=\(.status)"] | join(" ")' "$INGESTION_RESPONSE_FILE")"
    record_pass "POST /api/ingestions → 200, outcome=$ingestion_outcome, saved=$itineraries_stored ($provider_summary)"

    if [ "$ingestion_outcome" = "COMPLETE" ] || [ "$ingestion_outcome" = "PARTIAL" ]; then
        record_pass "the ingestion did not fail entirely (partial results allowed)"
    else
        record_failure "the ingestion ended as $ingestion_outcome"
    fi
}

check_keyset_pagination() {
    print_section "3. Search with keyset pagination"
    first_page_file="$TEMPORARY_DIRECTORY/page-1.json"
    second_page_file="$TEMPORARY_DIRECTORY/page-2.json"

    first_page_status="$(save_response_and_print_status "$first_page_file" "$BASE_URL/api/itineraries?limit=$PAGE_SIZE")"
    if [ "$first_page_status" != "200" ]; then
        record_failure "GET /api/itineraries returned HTTP $first_page_status"
        return
    fi
    first_page_count="$(jq -r '.count' "$first_page_file")"
    next_cursor="$(jq -r '.nextCursor // empty' "$first_page_file")"
    if [ -z "$next_cursor" ]; then
        record_failure "page 1 ($first_page_count results) has no nextCursor"
        return
    fi
    record_pass "page 1: $first_page_count itineraries and nextCursor=$next_cursor"

    second_page_status="$(save_response_and_print_status "$second_page_file" --get \
        --data-urlencode "limit=$PAGE_SIZE" --data-urlencode "cursor=$next_cursor" "$BASE_URL/api/itineraries")"
    if [ "$second_page_status" != "200" ]; then
        record_failure "page 2 returned HTTP $second_page_status"
        return
    fi
    second_page_count="$(jq -r '.count' "$second_page_file")"

    repeated_ids="$(jq -n -r --slurpfile first "$first_page_file" --slurpfile second "$second_page_file" \
        '[$first[0].items[].id] - ([$first[0].items[].id] - [$second[0].items[].id]) | join(",")')"
    if [ "$second_page_count" -gt 0 ] && [ -z "$repeated_ids" ]; then
        record_pass "page 2: $second_page_count itineraries and no id repeated from page 1"
    else
        record_failure "page 2: $second_page_count itineraries; repeated ids: '${repeated_ids}'"
    fi

    last_price_of_first_page="$(jq -r '.items[-1].finalPrice' "$first_page_file")"
    first_price_of_second_page="$(jq -r '.items[0].finalPrice' "$second_page_file")"
    if jq -n -e --argjson last "$last_price_of_first_page" --argjson first "$first_price_of_second_page" '$last <= $first' > /dev/null; then
        record_pass "price order continues across pages ($last_price_of_first_page ≤ $first_price_of_second_page)"
    else
        record_failure "the order breaks between pages ($last_price_of_first_page > $first_price_of_second_page)"
    fi
}

wait_until_sse_capture_contains() {
    expected_text="$1"
    for second in $(seq 1 15); do
        if grep -Eq "$expected_text" "$SSE_CAPTURE_FILE" 2>/dev/null; then
            return 0
        fi
        sleep 1
    done
    return 1
}

check_live_events_stream() {
    print_section "4. Real time (SSE /api/events)"
    if wait_until_sse_capture_contains "event: ?heartbeat"; then
        record_pass "SSE emits the initial heartbeat"
    else
        record_failure "SSE emitted nothing (is nginx buffering?)"
    fi
    if wait_until_sse_capture_contains "event: ?ingestion-completed"; then
        record_pass "SSE announced the ingestion (event: ingestion-completed)"
    else
        record_failure "SSE did not emit ingestion-completed after the ingestion"
    fi
}

# Bash's /dev/tcp instead of nc: nc is not installed everywhere, and a missing nc made every port look closed.
host_port_is_open() {
    timeout 2 bash -c "exec 3<>/dev/tcp/127.0.0.1/$1" 2>/dev/null
}

check_only_nginx_port_is_published() {
    print_section "5. Ports open on the host"
    if host_port_is_open "$ESUENA_HTTP_PORT"; then
        record_pass "port $ESUENA_HTTP_PORT (nginx) open"
    else
        record_failure "port $ESUENA_HTTP_PORT (nginx) closed"
    fi
    for internal_port in $INTERNAL_PORTS_THAT_MUST_BE_CLOSED; do
        if host_port_is_open "$internal_port"; then
            record_failure "port $internal_port OPEN on the host (it should be closed)"
        else
            record_pass "port $internal_port closed on the host"
        fi
    done

    published_services="$(docker compose ps --format '{{.Service}} {{.Ports}}' | grep -E '(0\.0\.0\.0|127\.0\.0\.1):[0-9]+' | cut -d ' ' -f 1 | sort -u | tr '\n' ' ')"
    if [ "$published_services" = "frontend " ]; then
        record_pass "docker compose only publishes frontend ports"
    else
        record_failure "services with published ports: $published_services"
    fi
}

main() {
    check_required_tools
    echo "E-sueña smoke test against $BASE_URL"

    check_all_services_are_healthy
    start_listening_to_live_events
    check_manual_ingestion_through_nginx
    check_keyset_pagination
    check_live_events_stream
    check_only_nginx_port_is_published

    echo
    echo "Result: $PASSED_CHECKS checks OK, $FAILED_CHECKS failed."
    if [ "$FAILED_CHECKS" -gt 0 ]; then
        exit 1
    fi
}

main
