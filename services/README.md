# Java services

Each service has its own folder and its own database, and never reads another service's data.

| Service | Responsibility |
|---|---|
| `gateway-service` | Routing, token check, rate limit, request ID |
| `identity-service` | Sign-up and approval, users, roles, sign-in |
| `capital-service` | Investors, shares, cash ledger, withdrawals, payouts |
| `operations-service` | Expenses, income, livestock, feed, staff, daily records |
| `prediction-service` | What-if simulation, feed forecast, sale advice |

A service is added to the parent `pom.xml` when its first code is written.
