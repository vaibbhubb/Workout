# Workout 1.5.1

A private, ad-free Android app (Android 8 or newer) using the existing vaibbhubb.in workout routine. The public source uses a generic launcher icon. No login, analytics SDK, ad SDK, or hosted UI is included.

- **Gym session:** pick up to eight verified exercises, plan two or three sets each and tick each set. The date-scoped draft stays local; saving records only checked sets with your actual reps. You can save a partial session or keep checking.
- **Workout:** six training days, offline form guides and finishers, direct YouTube tutorials for the 27 unique exercises, and editable exercise entries with sets, reps, weight, notes and date.
- **Food:** camera capture or system photo picker, optional dish/portion/calorie/protein logging, and optional AI assistance from your own endpoint. No image is saved with an entry. Capture files are removed after resizing, and the upload is a newly rendered JPEG, not the original.
- **History:** browse meals, workouts and daily sleep by date, including dedicated Yesterday and Today shortcuts. Record or edit sleep, and review 7, 30, 56 or 90 days of activity. Meals without calorie values aren’t counted as zero. Entries are stored on the device; enable private cloud sync if you want a second copy.
- **Privacy:** no cloud/phone backup, broad media or camera permission, or cleartext requests. The app requests Internet permission for optional photo estimation and optional private cloud sync; both are off until configured. Connection tokens are encrypted using Android Keystore. No third-party tracker is bundled.

## Optional private photo estimation

Photo estimation is optional. Saving the private website connection supplies its /estimate route and encrypted personal token. Settings → Optional photo AI → Advanced lets you supply a separate endpoint and token. A custom endpoint takes precedence. Never enter an AI provider key in the app.

The default is manual. In Food, choose **Set up automatic estimates** and review the destination. **Turn on** applies to future camera captures. Each new capture can send a resized JPEG without other form values. Gallery imports require an explicit tap. Manual estimates and clarifications can also send dish, portion and answer. A changed connection resets consent. Turn it off in Optional photo AI. Estimates are editable and only **Save meal** writes an entry. The server determines whether a clarification is needed.

`POST` requires Authorization `Bearer <personal access token>` and JSON body `{"image_base64":"<JPEG base64>","dish":"optional","portion":"optional","answer":"optional"}`. Return either `{"question":"…"}` or `{"dish":"…","portion":"…","calories_kcal":420,"protein_g":22,"note":"…"}`. The app does not follow redirects. Photos are limited to 1024 pixels on the longer side after re-encoding.

## Optional private site and sync

The app doesn't require hosting for offline use. To use the same logs on your phone and the private website, deploy the companion site, then open **Settings → Private website & cloud sync**. Enter the private website’s base HTTPS address and your personal sync token. The same token grants access to your cloud data, so don't share it. Saving the connection does not synchronize. Only **History → Sync now** exchanges records. Changes made during a transfer require another tap. It keeps offline changes if the network fails. Conflicting versions of one record use the newer timestamp. No photos are copied into cloud history.

The sync protocol uses authenticated `GET /api/logs` and `POST /api/logs` with records keyed by ID. Deletions are retained as tombstones so slips in connection don't recreate a removed log. The server is separate from the APK and is not automatically deployed by installing it.

## Install and rebuild

Download and open **Workout.apk** using your Android device. Android may ask you to allow the source app to install unknown apps; leave Play Protect on. The APK was compiled, aligned, signature-checked and inspected, but camera/install/UI were not exercised on a physical device here.

To build, install Android 36.1 SDK, Build Tools 36.0.0, Java 21/JDK, and have `zip` and `openssl`. Set `ANDROID_HOME` and run `tools/build-apk.sh` followed by `tools/verify.sh` (the latter also uses Python/Pillow). The build has no Android app dependencies. The first build generates a private signing key. Keep the original key and password private for in-place upgrades (which preserve logs); a different key cannot replace the existing install. Credentials are never included in the source archive. Use the same application ID and increment version code for each new build.

The routine and hinge diagram were adapted from the owner's [workout page](https://vaibbhubb.in/w/). Guide photos use the pinned [Free Exercise DB](https://github.com/yuhonas/free-exercise-db/tree/1970b4a8326c2e2f65d289aca7f9b7420fddf48e) dataset and bundled license. Do not add private artwork, records, or signing material to the public source.


## Offline muscle browser

Open **Workout → Browse by muscles** from the Training screen. It covers 11 major groups with 128 selected exercises, anatomical region illustrations, and enlargeable offline form images. Back has Lats, Mid / upper back, and Lower back filters; Shoulders has Front, Lateral and Rear delts filters. The Rear delts cross-link in Back is informational and does not count as a back exercise. This is a reference screen; it does not add exercises to a session or change your logs.

The form photos are from [Free Exercise DB](https://github.com/yuhonas/free-exercise-db/tree/1970b4a8326c2e2f65d289aca7f9b7420fddf48e), pinned to the same revision as the existing Training guides. Files are compressed for offline use; redistribution terms are included in [the bundled Unlicense](app/assets/free-exercise-db-license.txt). The illustrated group silhouettes were drawn for Workout. The Friday straight-leg hanging raise and standing pronated EZ-bar reverse curl use labeled original Workout diagrams. The pinned source titled `Hanging_Leg_Raise` is photographed with bent knees; those photos are used only for the hanging knee raise, with the original source ID retained in the catalog. Run `python android/tests/check-muscle-catalog.py` from the repository root to verify coverage and photo pairing. Add `--decode-images` with Pillow to verify each image decodes; `--upstream-catalog` accepts the pinned `dist/exercises.json` to verify the muscle tags and exact source filenames.
