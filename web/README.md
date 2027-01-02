# Web

The FarmSight screens, and the only part that the internet can reach. Built with Next.js and TypeScript.

## Run it on a PC

You need Node 24. Start the core group, [identity-service](../services/identity-service/README.md) and the [gateway](../services/gateway-service/README.md) first. Then, in this folder:

```sh
npm ci           # once, and after package-lock.json changes
npm run dev      # http://localhost:3000
```

| Command                           | What it does                                 |
| --------------------------------- | -------------------------------------------- |
| `npm test`                        | Every test, without a browser or any service |
| `npm run coverage`                | The same, and fails below 80% of the lines   |
| `npm run lint`                    | Code rules, format and types                 |
| `npm run format`                  | Fixes the format                             |
| `npm run build`, then `npm start` | The version for real use                     |

`GATEWAY_URL` sets the address of the gateway. Without it, `http://localhost:8080` is used.

## Screens

| Address                                                | Who                       |
| ------------------------------------------------------ | ------------------------- |
| `/sign-in`, `/sign-up`, `/pending`, `/forgot-password` | Anyone                    |
| `/users`                                               | Super Admin               |
| `/profile`                                             | Everyone who is signed in |

## How a request travels

```
browser --form--> server action --REST--> gateway --> service
        --page--> proxy.ts, then the page --REST--> gateway --> service
```

The browser never calls the gateway and never sees the token.

- **Session.** The token is in a cookie that scripts can't read (`HttpOnly`) and that other websites can't use in a form (`SameSite=Lax`). `proxy.ts` renews it when less than 10 minutes are left. Someone who does nothing for 10 to 15 minutes may have to sign in again.
- **Who decides.** These screens hide what a role can't use, but that protects nothing. The gateway and the services check every request.
- **Request ID.** `proxy.ts` gives each request a new ID, which every service behind it logs.
- **Visitor's address.** `X-Forwarded-For` is passed on, because the gateway limits sign-ins by address.
- **Errors.** The services send a `code`, a sentence, and the fields that are wrong. The form shows them and keeps what was typed, except passwords.
- **Demo mode.** The users screen asks the gateway for `/demo`. Only if that address exists, it shows the button that resets the sample data.
- **Photos.** The browser makes a photo at most 512 pixels wide or high before sending it. That also removes the place where it was taken.

## Folders

| Folder           | Contents                                                                        |
| ---------------- | ------------------------------------------------------------------------------- |
| `src/app/(auth)` | Screens before sign-in                                                          |
| `src/app/(app)`  | Screens after sign-in, one folder each                                          |
| `src/components` | Parts that several screens use                                                  |
| `src/lib`        | Gateway calls, session and shared types                                         |
| `tests`          | Tests. They fill in the real forms, and only the gateway's answers are invented |
