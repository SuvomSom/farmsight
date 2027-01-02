# Gateway service

The one way in to the services behind it. It passes each request to the right service, after checking who sends it and how often. It has no database.

## Run it on a PC

Start [identity-service](../identity-service/README.md) first. Then, from the repository's main folder:

```sh
./mvnw -pl services/gateway-service -am spring-boot:run
```

It answers on `http://localhost:8080`, with the same addresses as the services behind it.

| Addresses | Service |
|---|---|
| `/auth/**`, `/users/**` | `identity-service` |

Another service gets its line in `application.yml` when it exists.

## What happens to a request

1. **Request ID.** It keeps the `X-Request-ID` it came with, or gets a new one. The service behind the gateway and the answer get the same ID, and every log line written for the request carries it.
2. **Token check.** The signature, the expiry time and the issuer must be right. Then the gateway asks identity whether the user may still come in, and remembers each answer for 30 seconds.
3. **Rate limit.** Too many requests in a minute are refused.
4. **Routing.** The token goes along, because each service checks the role again.

Only sign-up, sign-in, the two password reset addresses and the health check work without a token.

## Who is stopped, and when

| Change | The user is stopped |
|---|---|
| Blocked, or a new password | Within 30 seconds |
| Given another role | Within 30 seconds. They sign in again and get a token with the new role |
| Identity does not answer | Once the remembered answer is older than 30 seconds. The gateway can't tell who is allowed, so it lets nobody in |

## Limits

| Requests | Each minute | Counted by |
|---|---|---|
| Sign-up, sign-in and password reset together | 10 | Network address |
| Everything else | 300 | User, or network address without a token |

The web app must send the visitor's address in `X-Forwarded-For`. Otherwise all visitors together look like one.

## Errors

An error has a `code` for the screens and a readable `detail`. Errors from the services pass through unchanged. The gateway adds these:

| Code | Status | Meaning |
|---|---|---|
| `SIGN_IN_NEEDED` | 401 | No token, or one that no longer works |
| `TOO_MANY_REQUESTS` | 429 | Try again in a minute |
| `SERVICE_UNAVAILABLE` | 503 | A service does not answer |

A 401 without a code comes from a service that refused the token itself. It means the same as `SIGN_IN_NEEDED`.

## Known limits

- The counts are in memory. A restart clears them, and two copies of the gateway would each keep their own.
- Someone who guesses passwords from many network addresses gets 10 tries a minute from each.
- A request sent straight to another service skips these checks, so only the gateway may be reachable from outside.
