# Workout cloud companion

A standalone private workout, food and sleep log for an Android app and a browser. The interface and sync API use one shared database. There is no registration, advertising, analytics, public log route, or photo storage in the sync database. The page itself shows only a sign-in prompt until authenticated.

## Configuration and release safety

This is a source template. No live account or database identifiers are included. The Worker name is workout, D1 binding DB refers to workout-db, and ASSETS serves public. Use a deployment-only copy to set the D1 ID. Never create a second production database or reapply a migration to troubleshoot an existing connection. Keep the shared personal access token in the WORKOUT_ACCESS_TOKEN secret. Use a unique 32–256 character printable ASCII value. Never commit or transmit it in a chat.

Set FRONT_DOOR_ORIGIN to your own HTTPS hostname and replace the sample Vercel destinations with your Worker URL. The dedicated Vercel project rewrites both the root and child paths to the Worker. Keep unrelated projects and nameservers untouched. Direct-origin browser writes may be rejected with a custom origin. Android uses bearer authentication. Verify the current hosting settings independently before any future deployment. Worker logging and previews are disabled explicitly.

## Optional meal photo estimates

The AI binding runs Cloudflare Workers AI Gemma 4. No provider API key is needed on the phone. Camera estimates are opt-in, gallery selection is manual, and the user reviews estimates before saving. POST /estimate requires authorization and accepts a resized JPEG up to 1 MiB. It does not write photos to D1. Inference uses account quota. Use only the mock tests below for local validation. Do not start an AI-bound development server for offline tests.

## Verify

`node --test tests/*.test.mjs` uses real SQLite in memory to verify the migration and merge queries without creating accounts or writing to a cloud database.  Production cookies are Secure and host-only; use HTTPS for deployment. An optional Chromium smoke runs against the disposable `node tests/dev-server.mjs`; run `PLAYWRIGHT_MODULE=/path/to/playwright-core/index.mjs CHROMIUM_EXECUTABLE=/path/to/chrome node tests/browser-smoke.mjs` from a Node environment where Chromium is available.

The sync API is `GET /api/logs` and `POST /api/logs`; Android sends the personal token in a Bearer header, the website uses a 12-hour authentication cookie. POST accepts up to 50 records and upserts them by ID, preferring a strictly newer UTC update time. Deletes leave a tombstone so a stale offline client cannot restore a deleted entry. The web dashboard displays Today, Yesterday and the last 50 local calendar days. Empty or unlogged nutrition/sleep measurements are not shown as real zeros.

### Daily graphs and scores

Log cardio separately under **Workout → Cardio**. Enter exercise, minutes (including an explicit 0), and intensity. Old strength entries still sync unchanged. Charts show training sets, cardio minutes, sleep hours, calories, and habit score over 7, 14, or 50 days. Only adjacent logged days get a day-over-day change. Unlogged days appear as gaps, not zero.

The starter habit targets are 8 sets, 25 cardio minutes, 8 hours of sleep, and Sunday rest. These are editable tracking preferences, not recommendations. On an active day with all enabled goals logged, each contributes up to its target and the combined result is a 0–100 score. Rest days have no score and still show their sleep data. Set a goal to zero to disable it. Entries sync across Android and the web; adjust the scoring targets locally on each device to match if desired. A seven-day demonstration is generated only in the test run, not preloaded for real users.
