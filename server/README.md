# Larder Lists server

A single Docker container running [PocketBase](https://pocketbase.io), with the Larder Lists schema and hooks.

## Start it

```bash
cd server
docker compose up -d --build
docker compose logs -f larder     # watch the first start; migrations run automatically
```

Before the first build, check the [PocketBase releases](https://github.com/pocketbase/pocketbase/releases) and set `PB_VERSION` in the `Dockerfile` to the latest. The image builds for `amd64` or `arm64` (64-bit Raspberry Pi OS) automatically.

## First-time setup

1. Create the superuser account. The first start prints a one-time setup link in the logs, or run:
   ```bash
   docker compose exec larder /pb/pocketbase superuser upsert you@example.com 'a-long-password' --dir=/pb/pb_data
   ```
2. Open `http://<host>:8090/_/` and sign in.
3. **Settings → Mail settings:** configure SMTP. Email verification and password reset need it, and invites are only claimed once a user has verified their email.
4. **Collections → users → Options:** make sure email/password auth is on. Turn on MFA later when 2FA is added to the app.

## Going on the internet

Put PocketBase behind a reverse proxy with HTTPS before anyone signs in from outside your network. Passwords must never travel over plain HTTP. A minimal Caddyfile:

```
lists.example.com {
    reverse_proxy localhost:8090
}
```

## Backups

Everything lives in `server/pb_data/`. Stop the container (or use **Settings → Backups** in the admin UI) and copy that folder.

## What's in here

| Path | Purpose |
|---|---|
| `pb_migrations/` | Creates the collections and their access rules on first start |
| `pb_hooks/larder.pb.js` | Adds a household owner as member, seeds default aisle categories, and turns invites into memberships/shares |
| `pb_hooks/invites_lib.js` | Helper code shared by the hooks |

## Status

The migration and hooks were written for the PocketBase v0.23+ JavaScript API and **haven't been run yet**. Bring the container up, then check that the collections appear and the rules behave as expected (see `docs/DESIGN.md`).
