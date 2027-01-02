#!/bin/sh
# Starts Jenkins, SonarQube and the registry. Safe to run again: it changes only what is missing.
set -eu
cd "$(dirname "$0")/../.."

sonar=http://localhost:9000

compose() {
    docker compose --env-file .env -f deploy/compose.ci.yml "$@"
}

setting() {
    sed -n "s/^$1=//p" .env | tr -d '\r'
}

fail() {
    echo "FAILED: $1" >&2
    exit 1
}

# Calls SonarQube as admin with the given password. Further arguments go to curl. The password and
# the lines on standard input go through a pipe, because every program can read arguments.
sonar_as() {
    password=$1
    shift
    { printf 'user = "admin:%s"\n' "$password"; cat; } | curl -sS -K - "$@"
}

accepts() {
    sonar_as "$1" "$sonar/api/authentication/validate" < /dev/null | grep -q '"valid":true'
}

sonar_api() {
    path=$1
    shift
    sonar_as "$(setting SONAR_ADMIN_PASSWORD)" --fail-with-body "$sonar/api/$path" "$@" < /dev/null
}

sh deploy/scripts/init-env.sh > /dev/null 2>&1 || fail "init-env.sh"

echo "Building the Jenkins images..."
# Compose wants every secret file to exist, also for the services it does not start yet.
touch secrets/sonar-token
compose build -q

echo "Starting SonarQube and the registry. The first start takes a few minutes..."
compose up -d --wait sonarqube registry

new=$(setting SONAR_ADMIN_PASSWORD)
if ! accepts "$new"; then
    accepts admin || fail "SonarQube does not accept SONAR_ADMIN_PASSWORD from .env"
    printf 'data-urlencode = "%s"\n' "login=admin" "previousPassword=admin" "password=$new" |
        sonar_as admin --fail-with-body "$sonar/api/users/change_password"
    echo "created  the SonarQube admin password"
fi

if ! sonar_api "projects/search?q=farmsight" | grep -q '"key":"farmsight"'; then
    sonar_api projects/create -d project=farmsight -d name=FarmSight -d mainBranch=main \
        -d visibility=private > /dev/null
    echo "created  the SonarQube project"
fi
# Otherwise changes of fewer than 20 lines are not checked for coverage and duplication.
sonar_api settings/set -d component=farmsight -d key=sonar.qualitygate.ignoreSmallChanges -d value=false

# The token can only send analyses of this one project.
if ! printf 'header = "Authorization: Bearer %s"\n' "$(cat secrets/sonar-token)" |
    curl -sS -K - "$sonar/api/authentication/validate" | grep -q '"valid":true'; then
    sonar_api user_tokens/revoke -d name=jenkins > /dev/null
    sonar_api user_tokens/generate -d name=jenkins -d type=PROJECT_ANALYSIS_TOKEN -d projectKey=farmsight |
        sed -n 's/.*"token":"\([^"]*\)".*/\1/p' | tr -d '\n' > secrets/sonar-token
    [ -s secrets/sonar-token ] || fail "SonarQube gave no token"
    # Jenkins reads the token only when it starts.
    compose rm -sf jenkins > /dev/null 2>&1
    echo "created  secrets/sonar-token"
fi

echo "Starting Jenkins..."
compose up -d --wait

cat <<'TEXT'

Jenkins    http://localhost:8085   user admin, JENKINS_ADMIN_PASSWORD in .env
SonarQube  http://localhost:9000   user admin, SONAR_ADMIN_PASSWORD in .env
Registry   localhost:5000          user farmsight, REGISTRY_PASSWORD in .env
TEXT
