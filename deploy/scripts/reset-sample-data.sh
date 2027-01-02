#!/bin/sh
# Loads the sample data, or puts it back after a demo. The same as the button on "Users and roles".
# The services must be running in demo mode.
set -eu
cd "$(dirname "$0")/../.."
gateway=${GATEWAY_URL:-http://localhost:8080}

password=$(sed -n 's/^SUPER_ADMIN_PASSWORD=//p' .env | tr -d '\r')

# The password and the token go to curl through a pipe. As arguments, every program on this
# computer could read them.
answer=$(printf '{"username":"superadmin","password":"%s"}' "$password" |
    curl -sS -H 'Content-Type: application/json' --data-binary @- "$gateway/auth/sign-in")
token=$(printf '%s' "$answer" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
if [ -z "$token" ]; then
    echo "Could not sign in as superadmin: $answer" >&2
    exit 1
fi

status=$(printf 'Authorization: Bearer %s\n' "$token" |
    curl -sS -o /dev/null -w '%{http_code}' -X POST -H @- "$gateway/demo/reset")
case $status in
    204) echo "The sample data is loaded." ;;
    404) echo "Demo mode is off. Set DEMO_MODE=true in .env and restart identity-service." >&2; exit 1 ;;
    *) echo "The reset failed with status $status." >&2; exit 1 ;;
esac
