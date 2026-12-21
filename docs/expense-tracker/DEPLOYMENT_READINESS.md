# CampusPay Expense Tracker: Deployment Readiness and Local Handoff

Last updated: 22 December 2026  
Project folder: `C:\Users\pabit\AndroidStudioProjects\CampusPay`  
Status: **local testing ready; live deployment and Git push intentionally not done**

## 1. The short version

- The expense tracker improvements are built, tested locally, and finished with the minor-polish pass (singular/plural credits, clearer empty states, accessibility labels and delete Undo). The Pixel_7 emulator is running the final debug APK against a **local** Firebase Emulator Suite, with seeded demo data and Arun signed in. It is left on the Spending screen for hand testing.
- **Nothing has been pushed to GitHub and nothing has been deployed to Firebase.** No live rules were deployed, no live database rows were written and no Firebase project configuration was changed.
- `campuspay-29c8a` is still linked in `.firebaserc` and `app\google-services.json`, and is still **not confirmed as the intended publish target**. Do not run `firebase deploy` against it.
- The local emulators happen to be started with `--project campuspay-29c8a` because the CLI needs a project label. This is only an **in-memory local namespace** on loopback (`127.0.0.1`). The debug app points Auth/Firestore at the local emulators, so local testing does not read from or write to live Firebase.
- This debug APK no longer hits `PERMISSION_DENIED` on the tracker: it signs in and loads/saves data on the local emulators. Release builds do not include the debug emulator overlay and are intended to keep using the configured backend; a release build was not made or tested in this pass.

## 2. Current Firebase and emulator facts

| Item | Current value | Notes |
| --- | --- | --- |
| Firebase project in `app\google-services.json` | `campuspay-29c8a` | Unchanged. **Not approved as a publish target** |
| Firebase CLI linked project in `.firebaserc` | `campuspay-29c8a` | Unchanged. Current local link only |
| Firebase CLI signed-in account | `pabitra@nomadhub.in` | Informational; account is not the target project |
| Running local emulators | Auth `127.0.0.1:9099`, Firestore `127.0.0.1:8080`, UI `127.0.0.1:4000`, hub `4400`, websocket `9150` | Started locally with `firebase.cmd emulators:start --only auth,firestore --project campuspay-29c8a`. In-memory only |
| Debug app emulator routing | `10.0.2.2:9099` and `10.0.2.2:8080` | Activated only by the debug manifest meta-data flag; Android emulator alias for host loopback |
| Isolated rules test project | `demo-campuspay` | Local Firestore emulator on temp port 8081; no live traffic |
| Emulator device | Pixel_7, Android 17 (API 37), `emulator-5554`, 1080 x 2400 | Local test device only |
| App on emulator | `com.example.campuspay` final debug version 1.0; `ACCESS_LOCAL_NETWORK` granted; signed in as Arun | Left on Spending, Dec 2026, 530 credits |
| Local demo accounts | `arun@campuspay.test` / `campus123`; `riya@campuspay.test` / `campus123` | Local Auth emulator only; not real accounts |
| Source control | Branch `main`, last commit `8751b2a` (5 Oct 2026); no commit or push in this pass | Working tree remains uncommitted (53 status entries) |

No live Firebase calls are needed for local testing. The emulator project label is not a deployment: the CLI is running `emulators:start`, not `deploy`, and `singleProjectMode: true` in `firebase.json` keeps all app traffic on the local emulator process.

## 3. What is ready

### Code and build

| Item | Location | Notes |
| --- | --- | --- |
| Android debug APK | `app\build\outputs\apk\debug\app-debug.apk` | Rebuilt 22 Dec 2026 00:16 local (12,857,867 bytes); installed on Pixel_7. Debug only, not signed for release or Play Store |
| Rules source of truth | `firestore.rules` | 589 lines; includes `excluded` rules. Ready to publish later only to a confirmed target |
| Rules QA copy | `qa-rules\firestore.rules` | Byte-for-byte identical to root file |
| Firebase emulator config | `firebase.json` | Adds local Auth/Firestore/UI host+ports and `singleProjectMode`; rules/index paths unchanged |
| Firestore indexes | `firestore.indexes.json` | Unchanged; no new composite index needed |
| App Firebase config | `app\google-services.json` | Unchanged |
| Local debug overlay | `app\src\debug\AndroidManifest.xml` | Debug only: `USE_LOCAL_EMULATORS=true`, cleartext allowed, `ACCESS_LOCAL_NETWORK` declared |
| App entry point | `CampusPayApp.java` | Debug/local mode calls `useEmulator` before first Auth/Firestore call and resets any stale live session once |
| Demo seed script | `qa-rules\seed-local-demo.mjs` | Writes only to local Auth/Firestore via `127.0.0.1`; safe to rerun |
| Rules test script | `qa-rules\test-rules.mjs` | 33 checks; run in temp copy with local emulator only |

### Fingerprints for the handoff

| File | SHA-256 |
| --- | --- |
| `firestore.rules` | `FC302F2DC69820C1DFAB484B28CB45538448C1D836AB918CBF60552DFDFE8FE2` |
| `qa-rules\firestore.rules` | `FC302F2DC69820C1DFAB484B28CB45538448C1D836AB918CBF60552DFDFE8FE2` |
| `firestore.indexes.json` | `FED5574E2A5D9BB317FA5552E9DCA746466674ACD15825CDFE16D1ED81D15E45` |
| `firebase.json` | `6C2195C026F6B19BD5A366AD475A4952CEFCA88AD103BD9E55D6D314ECB23D80` |
| `app\google-services.json` | `7F48D8E9E425872B9E468878369589F534023B9B374C35B206A96B151AB7C82A` |
| `app\build\outputs\apk\debug\app-debug.apk` | `E2DF70B358966CED3A80774028664CE1C3EE3B6C87268C9F7A8D3A1B3A378409` |
| `qa-rules\seed-local-demo.mjs` | `A61579E4BEB0ED1E25D5A6956661FC2743B3ECD79C8FE55507E79AF951F41BEF` |
| `qa-rules\test-rules.mjs` | `4F936DC45B94A2E565297E123AB1BB72B7BAE6D5F7659D13F6EAB1B9C1626522` |

If `firestore.rules` is edited before publishing, rerun the rules suite and update this table. Rules and QA copy must stay identical.

### Documentation

| Document | Covers |
| --- | --- |
| `CampusPay_Expense_Tracker_Plan.md` / `docs\expense-tracker\PLAN_AND_DESIGN.md` | Features, screens, data model, local emulator design, minor polish (credits wording, empty states, accessibility, delete Undo), changes, verification, local test path |
| `CampusPay_Deployment_Readiness.md` / `docs\expense-tracker\DEPLOYMENT_READINESS.md` | This handoff: running state, final APK fingerprint, publish steps (not run), rollback, rerun commands, open items |

### Checks already run today

| Check | Result | Touches live Firebase? |
| --- | --- | --- |
| `gradlew.bat testDebugUnitTest assembleDebug --console=plain` | `BUILD SUCCESSFUL`; final APK repackaged 22 Dec 2026 00:16 local | No |
| JVM unit tests, all classes | **65 passed, 0 failed, 0 errors, 0 skipped** | No |
| `ExpenseAnalyticsTest` | **23 passed**, including excluded-row maths, budget consistency warnings and singular credit wording | No |
| `CreditTextTest` | **3 passed**, covering singular/plural/grouped and capitalized standalone credit labels | No |
| Firestore rules suite on isolated local emulator | **33 PASS, 0 FAIL**, exit code 0 (rerun on 21 Dec; rules unchanged by polish) | No, demo project `demo-campuspay` only |
| Local demo seeding | 2 Auth users, 2 user docs, 8 expense docs, 1 budget doc, 2 market items, 1 event | No, loopback emulators only |
| Install final APK on Pixel_7 and walkthrough | Successful login, data load, edits, warning dialog, singular credit, empty states, accessibility labels and manual/wallet delete Undo exercised by hand | No, debug app routed to local emulators |

### Hand-test evidence on emulator

- Arun login succeeded against local Auth (`FirebaseAuth` notified uid `5u2bb4t5AP8o6MqhtCFDr7DVJ7oB`), and Dashboard loaded 800 Credits, 530 spent of 1,000 budgeted.
- App-UID sockets were only to `10.0.2.2:9099` and `10.0.2.2:8080`.
- Dashboard (final build): wallet "800 Credits"; spending card "530 credits", "of 1,000 credits budgeted · 53% used", "On track".
- Spending (final build): total 530 credits, five rows each with a separate singular/plural credit label under the amount. Month arrows have descriptions "Previous month" / "Next month", and Next is disabled on the current month. Transfer "Sent to Riya" is muted, struck through, grey, with meta "Not counted · Wallet transfer · Other · 12 Dec 2026 · Split for dinner. Not really spending." Row descriptions read e.g. "Canteen lunch, Food & drinks, 120 credits, 20 Dec 2026, Rice bowl and juice" and "Sent to Riya, Other, 100 credits, not counted, 12 Dec 2026, Split for dinner. Not really spending." Decorative initials are hidden from accessibility.
- Editing transfer: unchecked box -> ticked + saved -> total changed 530 -> 630; reopened -> checked; unticked + saved -> total 630 -> 530 and `excluded=true` in local Firestore. `source=transfer` and `sourceId=demo-ledger-transfer` preserved.
- Marketplace row "Campus hoodie" showed marketplace wording and checked box; manual "Canteen lunch" showed no wallet card.
- Analytics (final build): "530 credits", "of 1,000 credits budgeted · 53% used", "Daily average 24 credits · projected month end 747 credits · 9 days left", "Edit budget"; category bars/totals excluded the transfer. Moving to Sep 2026 showed "0 credits", "Nothing logged for this month yet." and "No spending in this month yet. Add an expense from Spending to see the category split."
- Budget warning: changed Food cap 300 -> 1200 under monthly 1000. Dialog "Check your budget" showed both warnings (Food limit 1,200 credits above 1,000 credits; category limits total 1,900 credits, 900 over). Review stayed on form; Save anyway persisted monthly 1000 / food 1200 and returned to Analytics. Demo data re-seeded afterward.
- Riya no-budget/empty states: Dashboard hint "No budget yet · open Spending to set one", "0 credits"; Spending empty card "Nothing logged this month yet" / "Tap Add expense below to log your first one. It takes a few seconds."; Analytics "0 credits", "No budget set", button "Set budget", category caption above, and "No trend yet. Log expenses for a month or two and the bars will fill in."
- Singular credit check: Riya's temporary 1-credit "Mint" expense showed "1 credit" as the Spending total, row `-1` over "credit", and description "Mint, Food & drinks, 1 credit, 22 Dec 2026". Row removed and demo re-seeded.
- Delete Undo, manual row: deleted "Canteen lunch" -> total 530 -> 410, Firestore 8 -> 7 docs, snackbar `Deleted "Canteen lunch"` with Undo. Undo restored 530 and the same `demo_lunch` ID with title, amount 120, category food, note, original `spentOn` and a fresh later server `createdAt`.
- Delete Undo, wallet-captured row: deleted excluded "Sent to Riya" -> total stayed 530, Firestore 8 -> 7 docs; Undo restored the same `demo_transfer` ID with `source=transfer`, `sourceId=demo-ledger-transfer`, `excluded=true`, original `spentOn`, and "Not counted" styling. Demo re-seeded afterward.
- Android 17 permission: revoked `ACCESS_LOCAL_NETWORK`, logged out, signed in again -> system prompt shown on Login tap -> Allow -> automatic continuation to Dashboard. Permission left granted for handoff.
- Final state: test rows cleared, demo re-seeded, Arun signed in, app left on Spending Dec 2026 (530 credits, 5 rows, transfer marked Not counted), screen kept awake (`stay_on_while_plugged_in=15`, timeout 30 minutes).

## 4. What publishing rules would change

Publishing later would deploy **only `firestore.rules`**. This has not been run.

### Expense tracker rules

- New `expenses/{expenseId}` collection:
  - Only a signed-in owner can read, create, update or delete rows where `userId == request.auth.uid`. Admins get no special access.
  - Required/allowed fields: `userId`, `title`, `amount`, `category`, `note`, `spentOn`, `createdAt`; optional `source`, `sourceId`, `excluded`.
  - `title` text 1â€“80; `amount` whole 1â€“1,000,000; `category` one of the 8 keys; `note` text up to 200; timestamps for `spentOn`/`createdAt`.
  - `createdAt` must equal server request time on create and is immutable; `userId` is immutable on update; only allow-listed keys.
  - `source` if present is `manual`, `marketplace` or `transfer`; `sourceId` if present is text up to 40 characters.
  - **`excluded` if present must be a boolean and the row must have `source` set to `marketplace` or `transfer`.** Manual rows and rows with no source cannot store it. This was added in this pass so "not counted" cannot be attached to arbitrary manual spending.
- New `budgets/{userId}` collection:
  - Owner-only read/write/delete; keys only `monthlyBudget`, `categoryBudgets`, `updatedAt`.
  - `monthlyBudget` whole 0â€“1,000,000 (0 = none); `updatedAt` == request time.
  - `categoryBudgets` map at most 8 entries, only the 8 real category keys, each whole 1â€“1,000,000.

### Also included in the rules file from earlier pending work

- Editing events and market items created before `createdBy`/`createdAt` existed now works; ownership fields are enforced only when present on the stored document.
- All other user, event, registration, attendance, transaction, market item and redemption rules remain as previously prepared locally.

### Not part of deployment

- No Cloud Functions.
- No new Firestore composite indexes.
- No Auth setting changes.
- No Storage rules, hosting, billing or extensions.
- No database rows or user accounts are created or changed by a rules deploy.
- App code is not delivered by Firebase. The debug APK is installed separately.

### Why debug emulator works now, and what release still needs

- Debug overlay sets `USE_LOCAL_EMULATORS=true`; `CampusPayApp` calls `FirebaseAuth.useEmulator` and `FirebaseFirestore.useEmulator` with host `10.0.2.2` and local ports. Debug overlay also allows cleartext and declares `ACCESS_LOCAL_NETWORK`, which `MainActivity` requests at login on Android 17.
- Release build type does not include `app\src\debug\AndroidManifest.xml`, so it has no flag, no cleartext opt-in and no local-network permission. It is intended to talk to the Firebase project configured in `google-services.json` as before.
- The live project currently has older rules without the `expenses`/`budgets` matches. Therefore a release build pointed at that unchanged project would still be denied by live rules until a confirmed target receives `firestore.rules`. This is unaffected by local emulator success.

## 5. Choosing the right target before publishing

Do this only when ready to publish.

1. Confirm the exact target Firebase project ID with the owner. It is not `campuspay-29c8a` unless they explicitly decide otherwise later.
2. Confirm the Google account with Owner/Editor access to that target.
3. Check what the app is wired to in `app\google-services.json` versus the CLI link in `.firebaserc`.

| Situation | What to update later |
| --- | --- |
| Target is already the project in `app\google-services.json` | No app config change; check `firebase use` and deploy explicitly |
| Target is a different project | Select CLI target; replace `app\google-services.json` with Android config for package `com.example.campuspay` from that project; rebuild/reinstall; enable Email/Password Auth and Firestore there; prepare safe test data |

Do not paste `google-services.json` contents into docs or chat.

## 6. Publishing later (not run; do not run against `campuspay-29c8a` without explicit approval)

### Step 1: Check tool and account

```powershell
cd C:\Users\pabit\AndroidStudioProjects\CampusPay
firebase.cmd --version
firebase.cmd login:list
firebase.cmd projects:list
```

Use an account that can access the confirmed target.

### Step 2: Point the CLI at the confirmed target

```powershell
firebase.cmd use --add
firebase.cmd use
```

Or pass `--project <TARGET_PROJECT_ID>` explicitly on the deploy command.

### Step 3: Back up live rules first

In the target project's Firebase console: Firestore Database -> Rules. Copy the entire current live rules into a dated backup outside the deploy path, e.g. `backups\firestore-live-before-expense-tracker-YYYY-MM-DD.rules`. This is the rollback copy.

### Step 4: Confirm the tested file

```powershell
Get-FileHash .\firestore.rules -Algorithm SHA256
Get-FileHash .\qa-rules\firestore.rules -Algorithm SHA256
```

Both must match the hash in section 3. If rules changed, rerun section 9 first and update docs.

### Step 5: Deploy only rules to the confirmed target

```powershell
firebase.cmd deploy --only firestore:rules --project "<TARGET_PROJECT_ID>"
```

Expected: successful rules release. This has **not** been executed. Never substitute `campuspay-29c8a` unless the user explicitly confirms it later.

If the target differs from `google-services.json`, replace that file, rebuild with `.\gradlew.bat assembleDebug` (ideally test a release build too), and install fresh.

## 7. Smoke test after future publishing

Use a test account on the confirmed target, not real student data.

1. Sign in; Dashboard Spending card loads without error toast.
2. Open Spending; no `PERMISSION_DENIED`; current month pager, summary, Budget and Analytics buttons load.
3. Add expense 100 "Lunch" Food; expect "Expense added", row `-100`, total 100, status No budget. Manual row shows no wallet card.
4. Set monthly budget 500; expect "Budget saved", 20% used, On track.
5. Edit Lunch to 120; expect updated total 120. Add and delete a throwaway row; total returns.
6. Add 280 (total 400, exactly 80%); expect Watch out and 80% notification if allowed.
7. Add 99 (499, 99%); expect Watch out, not Over budget (floor percentage).
8. Add 1 (500, 100%); expect Budget used up and "Monthly budget used up" alert.
9. Add 1 more (501); expect Over budget and "Monthly budget exceeded" mentioning 1 over.
10. Analytics: check hero/pace/suggestions/categories/trend, and Edit budget opens editor when a budget exists.
11. Set budget warnings: with monthly 500, set a category limit 600 and save; dialog warns cap > monthly. With 300 + 300, dialog warns limits total 600, 100 over. Review stays; Save anyway persists. Clear/reset budget when done.
12. No-budget wording: with no budget set, Dashboard reads "No budget yet · open Spending to set one"; Analytics button reads "Set budget".
13. Auto-capture: redeem a marketplace item and send credits to a second student. Expect Shopping and Other rows. Edit transfer, untick Count in spending totals, save; total drops by transfer amount and row shows Not counted. Tick/save restores. Manual row has no checkbox.
14. Privacy: second account cannot see first account's expenses/budget. Rules suite also checks cross-user read, budget overwrite and delete denial.
15. Minor polish: adding amount 1 shows "1 credit"/"credit" instead of plural; an empty month shows the category-empty caption with no empty chart wording unless all six bars are empty; delete shows an Undo snackbar and Undo restores the same row; month arrows announce Previous/Next month to a screen reader.

Alerts are remembered on-device per user, month and threshold. To re-rehearse alerts, clear app storage or use another test account.

## 8. Rollback

- **Rules (only after any future publish):** republish the saved pre-deploy rules in Firebase console or deploy the backup file. Existing expenses/budgets are not deleted; old rules may simply deny those collections.
- **App:** uninstall debug/release APK or reinstall previous APK. Wallet data lives in the configured backend, not in APK.
- **Local test data:** local emulator data is in-memory; stop/restart local emulators or rerun seed script to reset. No live data is affected.
- No automatic destructive step exists in this release.

## 9. Rerunning checks locally

### Build and JVM tests

```powershell
cd C:\Users\pabit\AndroidStudioProjects\CampusPay
.\gradlew.bat testDebugUnitTest assembleDebug --console=plain
```

Expected: `BUILD SUCCESSFUL`; test reports in `app\build\reports\tests\testDebugUnitTest\` and XML in `app\build\test-results\testDebugUnitTest\`. Latest totals: **65 tests, 0 failures**; `ExpenseAnalyticsTest` 23 and `CreditTextTest` 3.

### Firestore rules tests without a live project

The harness uses `@firebase/rules-unit-testing` and a local Firestore emulator. `node_modules` is deliberately not kept in `qa-rules`; install in a temp copy. The currently running local app stack uses port 8080/hub 4400, so the temp suite should use an isolated Firestore port (8081) as below.

```powershell
$src = 'C:\Users\pabit\AndroidStudioProjects\CampusPay\qa-rules'
$tmp = 'C:\Users\pabit\AppData\Local\Temp\opencode\campuspay-qa-rules'
if (Test-Path $tmp) { Remove-Item -Recurse -Force $tmp }
New-Item -ItemType Directory -Force -Path $tmp | Out-Null
Copy-Item "$src\package.json","$src\package-lock.json","$src\test-rules.mjs","$src\firestore.rules" -Destination $tmp
@'
{
  "firestore": { "rules": "firestore.rules", "indexes": "firestore.indexes.json" },
  "emulators": {
    "firestore": { "host": "127.0.0.1", "port": 8081 },
    "ui": { "enabled": false }
  }
}
'@ | Set-Content -LiteralPath "$tmp\firebase.json" -Encoding ascii
Set-Location $tmp
npm ci --no-audit --no-fund
firebase.cmd emulators:exec --project demo-campuspay --only firestore --config firebase.json "node test-rules.mjs"
```

Expected: **33 `PASS` lines, 0 `FAIL`, exit code 0**. Emulator logs include expected `PERMISSION_DENIED` messages for rejection cases. If root and QA rules differ, copy root over QA first and recheck hashes.

## 10. Local emulator: running state and restarting

### Currently running

- Firebase Emulator Suite (local only): Auth `127.0.0.1:9099`, Firestore `127.0.0.1:8080`, UI `http://127.0.0.1:4000/`. In-memory data was re-seeded with `qa-rules/seed-local-demo.mjs`; the temporary Riya test expense was cleared first.
- Android emulator: Pixel_7, `emulator-5554`, Android 17, running. Final debug APK (built 22 Dec 2026 00:16 local) installed; `ACCESS_LOCAL_NETWORK` granted; `svc power stayon true` and 30-minute screen timeout set.
- App: signed in as Arun (`arun@campuspay.test`), on **Spending -> Dec 2026**, showing **530 credits**, 5 rows and the "Sent to Riya" transfer with "Not counted" styling.

### If the Firebase local emulators need restarting

Open a PowerShell window in the project and leave it running:

```powershell
cd C:\Users\pabit\AndroidStudioProjects\CampusPay
firebase.cmd emulators:start --only auth,firestore --project campuspay-29c8a
```

Wait for Auth/Firestore to report ready, then in a second terminal seed the in-memory data:

```powershell
cd C:\Users\pabit\AndroidStudioProjects\CampusPay
node qa-rules\seed-local-demo.mjs
```

Optional: open `http://127.0.0.1:4000/` to inspect local Auth/Firestore in the Emulator UI. This data vanishes when the local suite stops. After a restart, if the app's cached login complains, log out via Profile -> Logout and sign in as Arun with `campus123`.

### If the Android emulator needs restarting

```powershell
$sdk = 'C:\Users\pabit\AppData\Local\Android\Sdk'
Start-Process "$sdk\emulator\emulator.exe" -ArgumentList '-avd','Pixel_7','-no-boot-anim'
& "$sdk\platform-tools\adb.exe" wait-for-device
& "$sdk\platform-tools\adb.exe" shell input keyevent KEYCODE_WAKEUP
& "$sdk\platform-tools\adb.exe" shell wm dismiss-keyguard
& "$sdk\platform-tools\adb.exe" shell am start -n com.example.campuspay/.MainActivity
```

If app data was cleared, log in as Arun; on first Login tap Android 17 shows the local-network/nearby-device prompt -> tap **Allow** so the debug app can reach the emulators on this PC.

## 11. Work status and open items

### Source control

- Branch `main`, last commit `8751b2a` on 5 Oct 2026; no commit and no push in this pass.
- Working tree: **53 Git status entries (26 modified tracked files and 27 untracked entries)** including earlier pending wallet/notification/role changes, this tracker and its minor-polish files. Documentation lives under `docs\expense-tracker\` and is untracked like the rest.
- Nothing was published to GitHub or Firebase.

### What this pass changed

1. Debug builds route Auth + Firestore to local Firebase Emulator Suite (`CampusPayApp`, debug manifest overlay, local emulator `firebase.json`, one-time stale session reset, Android 17 `ACCESS_LOCAL_NETWORK` runtime request in `MainActivity`).
2. Local seed script (`qa-rules/seed-local-demo.mjs`) with Arun + Riya and a multi-month demo dataset.
3. Dashboard no-budget hint corrected; Analytics budget button dynamic ("Set budget" / "Edit budget").
4. Budget editor consistency warnings (`ExpenseBudget.consistencyWarnings`), non-blocking dialog with Review / Save anyway.
5. Auto-captured expense explanation + "Count in spending totals" checkbox; excluded rows muted/struck/marked "Not counted" and ignored by all totals/analytics/monitor; rules allow `excluded` only on marketplace/transfer rows.
6. Removed `MAX_EXPENSES = 500` limit; loads all user expenses.
7. Excluded-row and budget-warning tests: added 4 JVM tests (61 total at that stage), 2 rules checks (33 total), docs refreshed.
8. Minor polish: shared `CreditText` singular/plural formatting applied to Spending, Dashboard, Analytics, row units, budget lines, budget-warning credit nouns, notifications and related wallet credit displays; action-oriented Spending/Analytics empty states; month-arrow descriptions and row accessibility summaries with decorative initials hidden; delete Undo returning deleted row data through Activity Result and restoring the same document ID with fresh server `createdAt`. Added 4 JVM tests (3 `CreditTextTest`, 1 singular warning case); final suite **65 tests, 0 failures**, `ExpenseAnalyticsTest` 23. Final APK installed and hand-checked; docs refreshed again.

### Open items

- [ ] Confirm which Firebase project should eventually receive the rules. `campuspay-29c8a` is still not approved for publishing.
- [ ] When confirmed and approved, back up target's live rules, check hash, publish `firestore.rules` to explicit target, then run post-publish smoke test.
- [ ] If target differs from `google-services.json`, update app config and rebuild; test a release build against that backend.
- [ ] Decide whether to commit and push the work (including earlier pending changes). Not done.
- [ ] Optional later work: paginate very large expense histories, hand-test notifications, release signing/Play Store packaging.

### Known product limits (by design or later)

- Whole Campus Credits only; no decimals or real currency.
- One monthly budget per user reused across months.
- Eight fixed categories and colours.
- Full expense list loaded per user, no client row cap. No pagination yet.
- Alerts are evaluated on-device after saving expense/budget or capturing a wallet spend; no server push and no midnight trigger.
- Auto-capture covers marketplace redemptions (Shopping) and outgoing transfers (Other) only. Incoming credits/attendance rewards are not expenses.
- Auto-capture writes happen after wallet success; a failed expense write never rolls back or blocks the wallet action.
- Delete Undo is available only while the post-delete snackbar is visible; once it expires, the delete is final.
- `Readme.md` predates several features and was not rewritten in this pass.

## 12. One-line handoff

Local demo is running on Pixel_7 against loopback Firebase emulators with Arun signed in on Spending (530 credits, “Not counted” transfer intact); the minor polish is in, everything is local only, nothing is deployed or pushed, and `campuspay-29c8a` remains off-limits for publish until explicitly approved.
