# Identity service

Knows who everyone is: sign-up with approval, roles, sign-in, profiles and password reset. It has its own database, `identity`.

## Run it on a PC

Start the core group first (see [deploy](../../deploy/README.md)). Then, from the repository's main folder:

```sh
./mvnw -pl services/identity-service -am spring-boot:run -Dspring-boot.run.profiles=local
```

It answers on `http://localhost:8081`. Emails arrive in the test mailbox at `http://localhost:8025`. To send real ones, add the mail lines from `.env.example` to `.env`.

## Addresses

| Address | What it does | Who |
|---|---|---|
| `POST /auth/sign-up` | Apply for an account and a role | Anyone |
| `POST /auth/sign-in` | Get a token | Anyone with an active account |
| `POST /auth/renew` | Exchange a working token for a newer one | Signed in |
| `POST /auth/password-reset` | Ask for a code by email | Anyone |
| `POST /auth/password-reset/confirm` | Set a new password with the code | Anyone with the code |
| `GET`, `PUT /users/me` | See or change one's own profile | Signed in |
| `GET`, `PUT /users/me/photo` | See or replace one's own photo | Signed in |
| `GET /users?status=PENDING` | List users | Super Admin |
| `POST /users/{id}/approve`, `reject`, `block`, `unblock` | Decide about an account | Super Admin |
| `PUT /users/{id}/role` | Give another role | Super Admin |
| `GET /demo` | Ask whether demo mode is on | Super Admin, in demo mode only |
| `POST /demo/reset` | Put the sample users back | Super Admin, in demo mode only |

Every other address is closed. An error has a `code` for the screens, such as `ACCOUNT_PENDING`, and a readable `detail`.

## Status of an account

```
sign-up --> PENDING --approve--> ACTIVE --block----> BLOCKED
               |                 ACTIVE <--unblock-- BLOCKED
               +--reject---> REJECTED
```

- Nobody can apply to be a Super Admin. The form and the database both refuse it.
- The last active Super Admin can't be blocked or given another role. The rows are locked first, so this holds even when two of them block each other at the same moment.

## The first Super Admin

Someone has to approve the first user. When the service starts and there is no Super Admin, it creates one:

| | |
|---|---|
| Username | `superadmin` |
| Password | `SUPER_ADMIN_PASSWORD` in `.env`, a random value made by `deploy/scripts/init-env.sh` |
| Email | `superadmin@farmsight.example`, which is not a real address |

- Later starts change nothing, even if the value in `.env` changes.
- After the first sign-in, change the email to a real one. Until then, reset codes for this account reach only the test mailbox.
- Without the password in the settings, nobody is created and the log shows a warning.

## Demo mode and sample users

With `DEMO_MODE=true` in `.env`, a Super Admin can load invented users, and put them back after each demo. **Never turn it on for a real farm: a reset deletes every other account.**

| Username | Role | Status |
|---|---|---|
| `owner` | Owner | Active |
| `manager` | Manager | Active |
| `investor1`, `investor2`, `investor3` | Investor | Active |
| `staff` | Staff | Active |
| `former-staff` | Staff | Blocked |
| `applicant1`, `applicant2` | Asked for Investor and Staff | Waiting |

- Load or reset them with `deploy/scripts/reset-sample-data.sh`, or with the button on the "Users and roles" screen.
- They all have the same password, `SAMPLE_USER_PASSWORD` in `.env`. Without a good one, the service does not start in demo mode.
- A reset gives the same users with the same IDs every time. It happens completely or not at all.
- The first Super Admin is kept, with the same password, and becomes an active Super Admin again if someone changed that.
- Without demo mode, both addresses answer "not found", even to a Super Admin.

## Tokens

- A token is signed with a private key that only this service has. The other services use the public key, which can check a token but can't make one.
- It works for 15 minutes. The web app renews it while the user is active, up to 12 hours after sign-in.
- It holds the user ID, farm ID and role, and nothing private.
- This service looks the user up on every request, so blocking, a new role or a new password work here at once. The [gateway](../gateway-service/README.md) asks this service, and stops the user everywhere within 30 seconds.

## Passwords and codes

- A password has at least 10 characters and doesn't contain the username. Only its bcrypt hash is saved.
- A reset code has 8 digits, works once and for 10 minutes, allows 5 wrong guesses, and can be requested 3 times an hour. Only its hash is saved.
- An unknown user gets the same answer as a wrong password, and asking for a code never tells whether the address has an account. Sign-up does say when a username or email is taken.
- A new email address needs the password, because reset codes go there.

## Not here yet

- This service does not limit how often someone can try to sign in. The [gateway](../gateway-service/README.md) does.
- There is no screen or address for changing a password one still knows. Use the reset code.
