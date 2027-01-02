# Deployment

Docker Compose files, the Jenkins pipeline, monitoring settings and scripts. Everything runs on one PC, in groups that start separately.

## Core group

`compose.core.yml` starts PostgreSQL, Kafka and Mailpit, a test mailbox that catches every email and delivers none. The services and the web app join it when they are written.

Run these from the repository's main folder. On Windows, use Git Bash for the scripts.

```sh
sh deploy/scripts/init-env.sh       # once: creates .env and the token keys
docker compose --env-file .env -f deploy/compose.core.yml up -d --wait
sh deploy/scripts/check-core.sh     # checks logins, databases and Kafka
docker compose --env-file .env -f deploy/compose.core.yml down
```

`down` keeps the data. Adding `-v` **deletes all of it**.

| | From this PC | From another container |
|---|---|---|
| PostgreSQL | `localhost:5433` | `postgres:5432` |
| Kafka | `localhost:29092` | `kafka:9092` |
| Mailpit, for sending | `localhost:1025` | `mailpit:1025` |
| Mailpit, for reading | `http://localhost:8025` | |

None of them can be reached from other computers.

| Database and login | Password in `.env` |
|---|---|
| `identity` | `IDENTITY_DB_PASSWORD` |
| `capital` | `CAPITAL_DB_PASSWORD` |
| `operations` | `OPERATIONS_DB_PASSWORD` |
| `prediction` | `PREDICTION_DB_PASSWORD` |

Each login can open only its own database. The databases, logins and passwords are created on the first start only. Changing a password in `.env` later does not change it in PostgreSQL.

## Sample data for a demo

1. Run `sh deploy/scripts/init-env.sh` again if `.env` has no `SAMPLE_USER_PASSWORD`. It keeps every value that exists.
2. Add `DEMO_MODE=true` to `.env`, and restart identity-service. **Never do this for a real farm.**
3. With the gateway and identity-service running:

   ```sh
   sh deploy/scripts/reset-sample-data.sh
   ```

This **deletes every account** except the first Super Admin, and then adds the [sample users](../services/identity-service/README.md#demo-mode-and-sample-users). Run it again after a demo to start fresh. The script signs in with `SUPER_ADMIN_PASSWORD`. If you changed that password in FarmSight, use the button on "Users and roles" instead.

## CI group

`compose.ci.yml` starts what checks the code: Jenkins, SonarQube and a private registry. It uses about 3 GB of memory while idle, and it does not start by itself with Docker.

```sh
sh deploy/scripts/start-ci.sh       # start, and set up what is missing
sh deploy/scripts/check-ci.sh       # passwords, settings, and a small Jenkins job
docker compose --env-file .env -f deploy/compose.ci.yml stop
```

| | Address on this PC | User | Password in `.env` |
|---|---|---|---|
| Jenkins | `http://localhost:8085` | `admin` | `JENKINS_ADMIN_PASSWORD` |
| SonarQube | `http://localhost:9000` | `admin` | `SONAR_ADMIN_PASSWORD` |
| Registry | `localhost:5000` | `farmsight` | `REGISTRY_PASSWORD` |

```
Jenkins (controller) --SSH--> agent --> Docker on this PC: builds and test containers
  screens, settings            |
  runs no builds               +--> SonarQube --> its own PostgreSQL
                               +--> registry
```

- **Settings are files.** Jenkins reads [jenkins.yml](jenkins/jenkins.yml) and the [jobs](jenkins/jobs/) at each start. After a change, run `docker compose --env-file .env -f deploy/compose.ci.yml restart jenkins`. Changes made on the screens are lost.
- **Builds run on the agent,** never on the controller, which holds the passwords and the settings.
- **The agent can control Docker on this PC,** because it builds images and starts test containers. That is as powerful as an administrator account. So only code from our own repository may run there, and never a pull request from a stranger.
- **SonarQube** uses its built-in quality gate, "Sonar way": new code needs at least 80% coverage, at most 3% duplication and no new problems. By default it skips the first two for changes of fewer than 20 lines. `start-ci.sh` turns that off.
- **Scanners are pinned by content** in the [agent's Dockerfile](jenkins/agent/Dockerfile), so nobody can replace them behind the same version name.
