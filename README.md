# FarmSight

A livestock farm management system. It keeps the farm's records and money in order, and helps to answer two questions: "What happens if we buy more animals?" and "Should we sell now or wait?"

**Status: under construction.** The project skeleton and quality checks come first. Nothing below is finished unless it is ticked.

- [x] Sign-up with approval, roles and sign-in
- [ ] Investors, shares, cash ledger, withdrawals and payouts
- [ ] Expenses, income, livestock, feed and daily records
- [ ] What-if simulation with payback time
- [ ] Sell-or-hold advice using rules, regression and a small neural network

All names, amounts and accounts in this repository are invented.

## Design

```
Browser
   | HTTPS
Next.js web                <- the only public entry point
   | REST
gateway-service
   +-- identity-service
   +-- capital-service
   +-- operations-service
   +-- prediction-service --> price-model (Python)

capital, operations and prediction exchange events through Kafka
```

Each Java service has its own PostgreSQL database.

| Part | Technology |
|---|---|
| Services | Java 25, Spring Boot 4.2, Spring Cloud 2026.0 |
| Messaging | Apache Kafka 4.4 |
| Database | PostgreSQL 18 |
| Price model | Python, FastAPI, scikit-learn |
| Web | Next.js 16, TypeScript |
| Pipeline | Jenkins, SonarQube, Docker |

## Folders

| Folder | Contents |
|---|---|
| `common/` | Shared technical code, with no business rules |
| `contracts/` | One JSON Schema for each Kafka topic |
| `services/` | The five Java services |
| `web/` | The screens |
| `deploy/` | Docker Compose files, pipeline, monitoring and scripts |
| `labs/` | Programs that are broken on purpose, for practice |
| `docs/` | Learning goals, notes and guides |

`price-model/` is added when its first code is written.

## Build

You need Java 25, and Docker for the integration tests. Maven is downloaded by the wrapper.

```sh
./mvnw test       # unit tests only
./mvnw verify     # also integration tests, format check and coverage check
./mvnw spotless:apply     # fix the code format
```

On Windows, use `mvnw.cmd`. The screens have their own commands, in [web](web/README.md).

## Before your first commit

1. Install [Gitleaks](https://github.com/gitleaks/gitleaks/releases) 8.30.1.
2. Turn on the commit check:

   ```sh
   git config core.hooksPath .githooks
   ```

3. If Gitleaks is not on your `PATH`, give its location:

   ```sh
   git config farmsight.gitleaks /path/to/gitleaks
   ```

The check blocks a commit that contains a possible secret, or that would publish a personal email address.

## Quality rules

A change is merged only when all of these pass:

- every test
- at least 80% line coverage in each service
- at most 3% duplicate code
- no secrets in the code
