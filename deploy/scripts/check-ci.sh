#!/bin/sh
# Checks the running CI group: nobody gets in without a password, the settings are applied, and a
# small Jenkins job finds every tool and pushes an image to the registry.
set -eu
cd "$(dirname "$0")/../.."

jenkins=http://localhost:8085
sonar=http://localhost:9000
registry=http://localhost:5000
cookies=$(mktemp)
trap 'rm -f "$cookies"' EXIT

setting() {
    sed -n "s/^$1=//p" .env | tr -d '\r'
}

fail() {
    echo "FAILED: $1" >&2
    exit 1
}

# Further arguments go to curl. The password goes through a pipe, because every program can read
# arguments.
as() {
    login=$1
    shift
    printf 'user = "%s"\n' "$login" | curl -sS -K - "$@"
}

status() {
    as "$1" -o /dev/null -w '%{http_code}' "$2"
}

# expect <what> <expected status> <login> <address>
expect() {
    answer=$(status "$3" "$4")
    [ "$answer" = "$2" ] || fail "$1: expected $2 but got $answer"
    echo "ok  $1"
}

admin="admin:$(setting JENKINS_ADMIN_PASSWORD)"
sonar_admin="admin:$(setting SONAR_ADMIN_PASSWORD)"

expect "Jenkins refuses a wrong password" 401 admin:admin "$jenkins/api/json"
expect "Jenkins accepts the one from .env" 200 "$admin" "$jenkins/api/json"
[ "$(curl -s -o /dev/null -w '%{http_code}' "$jenkins/api/json")" = 403 ] || fail "Jenkins is open to everyone"
echo "ok  Jenkins shows nothing without signing in"

expect "SonarQube refuses its first password" 401 admin:admin "$sonar/api/projects/search"
expect "SonarQube accepts the one from .env" 200 "$sonar_admin" "$sonar/api/projects/search"
as "$sonar_admin" "$sonar/api/settings/values?component=farmsight&keys=sonar.qualitygate.ignoreSmallChanges" |
    grep -q '"value":"false"' || fail "SonarQube ignores small changes"
echo "ok  SonarQube also checks small changes"
gate=$(as "$sonar_admin" "$sonar/api/qualitygates/show?name=Sonar%20way")
for rule in '"metric":"new_coverage","op":"LT","error":"80"' \
    '"metric":"new_duplicated_lines_density","op":"GT","error":"3"' \
    '"metric":"new_violations","op":"GT","error":"0"'; do
    case $gate in *"$rule"*) ;; *) fail "the quality gate has no rule $rule" ;; esac
done
echo "ok  The quality gate asks for 80% coverage, at most 3% duplication and no new problems"

expect "The registry refuses a wrong password" 401 farmsight:wrong "$registry/v2/"
expect "The registry accepts the one from .env" 200 "farmsight:$(setting REGISTRY_PASSWORD)" "$registry/v2/"

# A form needs a one-time value from the same session, which stops other websites from sending it.
crumb=$(as "$admin" -c "$cookies" "$jenkins/crumbIssuer/api/json" | sed -n 's/.*"crumb":"\([^"]*\)".*/\1/p')
job=$jenkins/job/check-tools
number=$(as "$admin" "$job/api/json?tree=nextBuildNumber" | sed 's/[^0-9]//g')
as "$admin" -b "$cookies" -H "Jenkins-Crumb: $crumb" -f -X POST "$job/build" || fail "the job did not start"
echo "    Jenkins runs the job \"Check the tools\", number $number..."
result=
for _ in $(seq 90); do
    result=$(as "$admin" "$job/$number/api/json?tree=result" | sed -n 's/.*"result":"\([A-Z]*\)".*/\1/p')
    [ -z "$result" ] || break
    sleep 1
done
[ "$result" = SUCCESS ] || fail "the job ended with \"${result:-no result after 90 seconds}\". See $job/$number/console"
echo "ok  The agent has every tool and can push to the registry"

echo "All CI checks passed."
