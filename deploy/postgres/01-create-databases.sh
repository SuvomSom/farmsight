#!/bin/sh
# Creates one database and one login for each service. A login can open only its own database.
# PostgreSQL runs this once, when its data volume is empty.
set -eu

export PGUSER=postgres PGDATABASE=postgres

create_database() {
    # The password goes through the environment, so it never appears in a command line or a log.
    SERVICE_PASSWORD=$2 psql -q -v ON_ERROR_STOP=1 -v service="$1" <<'SQL'
\getenv password SERVICE_PASSWORD
SET log_min_error_statement = panic;
CREATE ROLE :"service" LOGIN PASSWORD :'password';
CREATE DATABASE :"service" OWNER :"service";
REVOKE ALL ON DATABASE :"service" FROM PUBLIC;
SQL
}

create_database identity "$IDENTITY_DB_PASSWORD"
create_database capital "$CAPITAL_DB_PASSWORD"
create_database operations "$OPERATIONS_DB_PASSWORD"
create_database prediction "$PREDICTION_DB_PASSWORD"

# By default every login may also open these two.
psql -q -v ON_ERROR_STOP=1 -c 'REVOKE ALL ON DATABASE postgres, template1 FROM PUBLIC'
