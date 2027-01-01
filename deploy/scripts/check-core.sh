#!/bin/sh
# Checks the running core group: health, database separation, and one message through Kafka.
set -eu
cd "$(dirname "$0")/../.."
# Stops Git Bash on Windows from rewriting paths that belong to the container.
export MSYS_NO_PATHCONV=1

compose() {
    docker compose --env-file .env -f deploy/compose.core.yml "$@"
}

fail() {
    echo "FAILED: $1" >&2
    exit 1
}

for service in postgres kafka mailpit; do
    health=$(compose ps --format '{{.Health}}' "$service")
    [ "$health" = healthy ] || fail "$service is ${health:-not running}"
    echo "ok  $service is healthy"
done

compose exec -T postgres sh -s <<'SH' || fail "database check"
set -eu
# Connect by host name: PostgreSQL asks for no password on 127.0.0.1 inside the container.
sql() { PGPASSWORD=$1 psql -h "$(hostname)" -U "$2" -d "$3" -tAc 'select current_user' 2>&1; }

for login in identity capital operations prediction; do
    password=$(printenv "$(echo "$login" | tr a-z A-Z)_DB_PASSWORD")
    [ "$(sql "$password" "$login" "$login")" = "$login" ] || { echo "$login can't open its own database"; exit 1; }
    for other in identity capital operations prediction postgres template1; do
        [ "$other" != "$login" ] || continue
        case "$(sql "$password" "$login" "$other" || true)" in
            *"permission denied for database"*) ;;
            *) echo "$login was not refused by the $other database"; exit 1 ;;
        esac
    done
    case "$(sql wrong-password "$login" "$login" || true)" in
        *"password authentication failed"*) ;;
        *) echo "$login got in with a wrong password"; exit 1 ;;
    esac
    echo "ok  $login opens only its own database"
done
SH

compose exec -T kafka bash -s <<'SH' || fail "Kafka check"
set -euo pipefail
export KAFKA_HEAP_OPTS=-Xmx128m
cd /opt/kafka/bin
server=(--bootstrap-server kafka:9092)
topic=platform.check.$$
./kafka-topics.sh "${server[@]}" --create --topic "$topic" > /dev/null 2>&1
trap './kafka-topics.sh "${server[@]}" --delete --topic "$topic" > /dev/null 2>&1' EXIT
echo "hello $$" | ./kafka-console-producer.sh "${server[@]}" --topic "$topic"
received=$(./kafka-console-consumer.sh "${server[@]}" --topic "$topic" --from-beginning --max-messages 1 --timeout-ms 15000 2> /dev/null)
[ "$received" = "hello $$" ] || { echo "sent 'hello $$' but received '$received'"; exit 1; }
echo "ok  Kafka delivered a message"
SH

echo "All core checks passed."
