# Workout

**Train. Log meals. See your progress.** An ad-free Android workout journal you can use offline.

| Get the app | Visit the website | Read the workout guide |
| :--- | :--- | :--- |
| **[Download the Android APK](https://github.com/vaibbhubb/Workout/releases/download/v1.8.0/Workout-1.8.0.apk)** | **[Open workout.vaibbhubb.in](https://workout.vaibbhubb.in/)** | **[Open the public workout guide](https://vaibbhubb.in/w/)** |
| Android 8.0+. [Release and install instructions](https://github.com/vaibbhubb/Workout/releases/tag/v1.8.0). | Private dashboard. An access token is required to see logs. | No sign-in. See the training plan and exercise guides. |

## See it in action

| Monday Push A | Saturday Arms & Wrists | Back muscle filters |
| :---: | :---: | :---: |
| [<img src="docs/screenshots/ppl-push-180.png" width="230" alt="Monday Push A in Workout">](docs/screenshots/ppl-push-180.png) | [<img src="docs/screenshots/ppl-arms-180.png" width="230" alt="Saturday Arms & Wrists in Workout">](docs/screenshots/ppl-arms-180.png) | [<img src="docs/screenshots/ppl-back-180.png" width="230" alt="Back muscle filters in Workout">](docs/screenshots/ppl-back-180.png) |

*Android emulator previews. No personal journal data is shown.*

The app works without a website token for local logging. If you're updating Workout, install the new APK over the old one so you don't lose unsynced entries.

<details>
<summary>Setup and technical details</summary>

## Components

| Directory | Purpose |
| --- | --- |
| [android](android/README.md) | Android 8+ app, local journal, session drafts, encrypted connection credentials and tests |
| [cloud](cloud/README.md) | Cloudflare Worker, static dashboard, SQLite-compatible D1 migration and browser tests |
| [cloud/front-door](cloud/front-door/vercel.json) | Optional dedicated Vercel proxy for a custom hostname |

## Recording a session

Open **Workout** for the illustrated weekly plan: Push A, Pull A, Legs A, Push B, Pull B, Arms & Wrists, then Sunday rest. Scroll for all prescribed exercises and the separate cardio target. Swipe photos or tap the arrows on rows that list a prescribed alternative. Tap a star to record completed sets, enter total reps (both sides for one-sided exercises) and optional weight, then tap **Save workout**. For a plank, enter total hold seconds; no reps or weight are recorded. Only completed cards are saved, and switching screens does not sync your draft.

New entries store the actual total reps or hold seconds you entered; older entries keep their original per-set details. Save any open workout draft before installing the new schedule. Previous draft data stays on the device separately from the new plan. For example, 10 + 12 + 15 reps gives 37 total reps. At 25 kg, that is 925 kg of recorded volume.

## Sync and recovery

Open **Settings** to set up your private HTTPS website and personal access token. Only **Settings → Sync now** exchanges Android logs. **History & Progress** is below it. Saves stay on your phone until you sync. On the website, choose **Refresh log** to pull updates.

Android reads the remote collection, uploads pending changes in batches of 30 and checks the returned versions. Newer UTC timestamps win per ID. Deletion markers suppress stale copies. Correct device clocks matter. If records appear missing, check the selected date, drafts, History and connection status before editing. Keep app storage intact. Reinstalling after uninstall can lose unsynced records.

## Development

Follow the component guides for Android build tools and Worker configuration. Run the following from the repository root with Android SDK configured and Node.js 24 installed.

```sh
bash android/tools/build-apk.sh
bash android/tools/verify.sh
cd cloud
node --test tests/*.test.mjs
```

For browser tests start node tests/dev-server.mjs from cloud, then run node tests/browser-smoke.mjs with Playwright and Chromium as described in the cloud guide. Use synthetic fixtures only.

## Release checks

1. Confirm the APK signing certificate matches the installed release. Use an in-place upgrade.
2. Deploy the Worker that supports timed holds before distributing the new APK. Timed rows are stored in the existing D1 JSON column; there is no new database migration. For an existing Worker keep the deployed configuration and secrets. Copy updated public assets into the existing cloud project. Check the Worker name and D1 binding before deploying. The repository configuration contains placeholders.
3. Confirm signed-out requests to /api/logs receive HTTP 401. Save two dummy sets on Android. Refresh the website and verify both counts. Edit one set on the website, sync Android and verify the edit. Delete only test records.
4. For the dedicated proxy, verify the configured custom origin and both rewrites. Repeat the access and sync tests before switching clients.

## Privacy and release policy

This repository contains source code only. Keep your own journal database private and use your own server and access token. The exercise image license is in android/app/assets. Keep signing material, provider keys, access tokens, photos and real journals outside version control. A single shared token grants full log access. Rotate it if disclosed. Optional estimates send the selected image and notes to Cloudflare Workers AI. Review calories and protein before saving.

## Release history

- 1.8.0 adds the new six-day plan, Saturday Arms & Wrists, timed plank logging, and 128 offline exercise guides.
- 1.7.0 adds four stacked, swipeable exercise cards, star-based set logging, illustrated muscle browsing, and manual sync under Settings.
- 1.6.0 shows 12 exercise choices per training day and adds the offline illustrated Browse by muscles guide.
- 1.5.1 keeps saves local until Sync now. Optional camera estimates are independent of log sync.
- 1.5.0 adds per-set entry, upload confirmation, clearer draft status, printable ASCII passphrases and a compact dashboard with cloud counts.
- 1.4.0 Android and the 1.3 cloud package form the prior baseline.

## Continuous checks

Run `bash scripts/check.sh` from a Linux checkout with JDK 21, Node.js 24, curl and sha256sum. No Android SDK, production account or real journal is needed for this check. The script verifies the JSON dependency checksum and runs Java logic checks plus Node tests against in-memory SQLite. See [security practices](SECURITY.md).

The integration test creates four exercises with two different sets each in the Android session model, submits them through the Worker's token route, edits a single set using a web session, retries the older upload and merges the result back into the Android model. It asserts all eight sets and both loads survive, the later edit wins and no upload remains pending. Actual phone storage, Android network transport and hosted Cloudflare settings need a separate device test.

GitHub Actions runs the same command on pushes and pull requests. It has read-only repository permissions and no deployment or signing step.

</details>

Anatomy illustrations: see [artwork credits](android/app/assets/muscle-anatomy/NOTICE.txt). Exercise start and finish photos are credited separately to Free Exercise DB.
