---
id: SCAN-001
title: Trial of the barcode scanner on a fresh offline install
sprint: 2
release: v0.2.0
order: 3
area: scan
depends_on: []
---

## Problem and scope

The planned scanner is the Google code scanner (`com.google.android.gms:play-services-code-scanner`): no camera permission, but its module is downloaded by Google Play services and may be missing at the first launch without network. The choice is made on a real phone, before the scan screens are written.

Files: `docs/adr/0003-barcode-scanner.md`, `docs/adr/README.md`. The trial app lives on a branch that is never merged.

## The trial app

A throwaway debug APK with its own `applicationId` suffix (`.scanspike`), so that it installs as a new app:

- the manifest declares `com.google.mlkit.vision.DEPENDENCIES` = `barcode_ui`;
- one screen shows "module available: yes/no" (`ModuleInstall.areModulesAvailable`), an "Install module" button (`installModules`, with its progress and error), a "Scan" button (formats EAN-13, EAN-8, UPC-A, UPC-E), and the result: the code, "cancelled", or the error class, code and message.

## Trial by the maintainer

On an Android phone with Google Play services, with any packaged product:

1. Uninstall the trial app if present. Turn airplane mode on, Wi-Fi off.
2. Install the APK from the phone's file manager and open it. **Note** "module available".
3. Tap "Scan" and aim at a barcode. **Note**: does the camera view open; is the code read and equal to the one printed; otherwise the exact message, and after how long.
4. If it failed: turn the network on, tap "Scan" again, then "Install module" if it still fails. **Note** what happens and how long the download takes.
5. Turn airplane mode on again, close and reopen the app, scan. **Note** the result.
6. On the permission page of the app's settings, **note** whether the camera is listed.

If step 2 says "yes", another app had already brought the module: the trial cannot show a first launch without it. Say so; do not clear the data of Google Play services.

## Decision

- Step 3 reads the code: keep the Google scanner.
- Step 3 fails: follow the fallback of the project, ML Kit barcode scanning with its bundled model and CameraX, which adds the camera permission and grows the APK. The record gives the measured size.
- Inconclusive (module already there): keep the Google scanner, state the limit, and SCAN-003 shows a clear message when the module is not ready.

In all three cases the record also states what the chosen library adds to the merged manifest (permissions, components: `aapt2 dump badging` and `aapt2 dump xmltree`) and what it sends to Google according to the [ML Kit data disclosure](https://developers.google.com/ml-kit/android-data-disclosure), since `docs/architecture.md` says that no personal data is sent. The maintainer accepts or refuses that before the record is accepted.

## Dependencies

None.

## Acceptance criteria

- [ ] The trial APK is built from the pushed branch, with the command in the pull request; the branch is not merged and is deleted after the decision.
- [ ] The maintainer ran the steps; the observations are in the record, without the model or any identifier of the phone.
- [ ] ADR 0003 states context, decision, options, consequences (permissions, network, data sent, APK size) and is listed in `docs/adr/README.md`.
- [ ] `git diff origin/main` of the merged pull request touches `docs/` only.

## Business invariants

- The decision rests on what was observed, not on documentation alone.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies. The pull request is a documentation change: the trial code is not part of it.
