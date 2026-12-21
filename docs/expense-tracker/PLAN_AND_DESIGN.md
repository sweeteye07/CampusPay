# CampusPay Expense Tracker: Plan, Design and Local Test Handoff

Date: 22 December 2026  
Project: `C:\Users\pabit\AndroidStudioProjects\CampusPay`

## Status at a glance

The expense tracker is built, hardened for a second pass, and finished with a minor-polish pass. It is running against a **local** Firebase Emulator Suite on the Pixel_7 Android emulator. No live Firebase or GitHub action was taken.

| Check | Result |
| --- | --- |
| Debug app build | Successful; `app\build\outputs\apk\debug\app-debug.apk` rebuilt today at 00:16 local |
| JVM unit tests | **65 of 65 passed**, including 23 expense tracker tests and 3 credit-wording tests |
| Firestore rules suite | **33 of 33 checks passed** on an isolated local emulator (`demo-campuspay`) |
| Live rules deployed / Firebase pushed | **No.** Deployment remains on hold. `campuspay-29c8a` is still not an approved publish target |
| Git commit / push | **No.** All work remains local and uncommitted |
| Emulator | Pixel_7 (`emulator-5554`, Android 17) is running with the fresh debug APK, signed in as local demo student **Arun**, left on the **Spending** screen for hand testing |
| Local backend | Firebase Auth `127.0.0.1:9099`, Firestore `127.0.0.1:8080`, Emulator UI `http://127.0.0.1:4000/` |

For target warnings, publish steps and rollback, see `CampusPay_Deployment_Readiness.md` (stored alongside this file and in `docs\expense-tracker\`).

## 1. The plan

### The problem

CampusPay students earn and spend Campus Credits, but the wallet history only lists individual transactions. It does not answer "Am I overspending this month?", "Which category is eating my credits?" or "Why did a transfer show up as spending?"

### Who it is for

Every signed-in CampusPay user can keep a private spending log. Students get the most value because marketplace rewards and outgoing transfers are captured automatically from the wallet.

### What success looks like

- Logging an expense takes a few seconds: whole credits, a name and a category; note and past date are optional.
- A student can edit or delete a mistake.
- Wallet spending is captured without retyping it and without double counting.
- A user can set a monthly cap, optional category caps, and immediately see progress.
- The Dashboard shows this month's spending and uses wording that matches where the buttons actually go.
- Insights explain pace and suggest what to adjust.
- A transfer that is not really spending can be left out of totals, while remaining visible in the list.
- One user can never read or change another user's expenses or budget.

### Scope delivered

| Area | Delivered |
| --- | --- |
| Manual expenses | Add, edit, delete; amount in whole credits, title, 8 categories, optional note and date |
| Monthly list | Current and earlier months, month total, empty state |
| Budgets | One overall monthly cap plus optional caps for each category; non-blocking consistency warnings |
| Dashboard | "Spending this month" card with total, budget progress, status and truthful no-budget hint |
| Analytics | Budget pace, projected month end, daily average, category breakdown, 6-month trend |
| Suggestions | Plain-language rules for over budget, near cap, fast pace, heavy category, category over cap, month-on-month change and no data |
| Auto-capture | Marketplace rewards become Shopping rows; outgoing transfers become Other rows |
| Spending choice | Auto-captured rows explain their origin and offer a "Count in spending totals" checkbox |
| Minor polish | Singular/plural credit wording, action-oriented empty states, screen-reader labels and delete Undo |
| Alerts | Device notification at 80% of the monthly budget, then at used-up/exceeded, deduplicated per user, month and threshold |
| Loading | Every expense belonging to the signed-in user is loaded; no hidden 500-row ceiling |
| Local test mode | Debug builds use the local Auth and Firestore emulators; release builds keep the configured Firebase project |
| Protection | Private Firestore rules, owner-only reads/writes, field, range, type and source checks |

### Deliberately out of scope

- Real currency, paise, cents or exchange rates. CampusPay uses whole Campus Credits only.
- Receipts, photos, CSV export, search, custom categories or shared budgets.
- Separate budgets per month. One monthly budget per user is reused each month.
- Server-side wallet hooks or Cloud Functions. Auto-capture runs in the app after the wallet action succeeds.
- Pagination for very large histories. This pass removes the arbitrary cap and loads the user's full list; a college project with a few hundred rows is fine. Pagination is later work if real usage grows.

## 2. The design

### Look and feel

| Element | Choice |
| --- | --- |
| Background | Soft lavender `#F4F5FB` |
| Cards | White, rounded, subtle elevation |
| Primary action / links | Indigo `#4F46E5` |
| Headings and amounts | Dark navy `#12142B`, bold |
| Secondary text | Cool grey `#6B7280` |
| Healthy state | Green `#16A34A` |
| Warning state (80% to 99%) | Amber `#F59E0B` |
| Used up or over budget | Red `#DC2626` |
| Excluded rows | Same card, muted and lowered alpha, title struck through, amount grey, meta starts with "Not counted · " |

Category colours: Food amber, Transport teal, Books indigo, Shopping pink, Events violet, Health green, Subscriptions sky blue, Other grey.

### Screen flow

```text
Dashboard
  |-- tap "Spending this month" card ----------> Spending list (this month)
  |                                               |-- arrows change month
  |                                               |-- Budget button -----> Monthly budget editor
  |                                               |-- Analytics button --> Spending analytics
  |                                               |-- Add expense -------> Add expense form
  |                                               |-- tap an expense ----> Edit expense form
  |
  +-- tap "Analytics & suggestions" ----------> Spending analytics
                                                  |-- Set/Edit budget ---> Monthly budget editor
                                                  |-- notification tap --> Spending analytics

Wallet actions
  |-- Redeem a marketplace reward --> wallet succeeds --> auto-log Shopping expense
  +-- Send credits to a student -----> wallet succeeds --> auto-log Other expense
```

### Screens

**1. Dashboard card**

The "Spending this month" card shows the month total, status pill (No budget, On track, Watch out, Budget used up, Over budget), budget line and progress bar. Tapping the card opens the Spending list. The Analytics button opens Analytics.

When no budget is set, the hint now reads **"No budget yet · open Spending to set one"** rather than claiming the card itself adds a budget. The whole card opens Spending, where the Budget button lives.

**2. Spending list**

- Opening on the current month. Arrows go back in time; the right arrow is dimmed and disabled on the current month. Screen readers hear "Previous month" and "Next month".
- Summary card shows the selected month's total, budget line with credit units, status and progress.
- Rows show category initial, title, source label when present, category, date, note if present and amount with a separate singular/plural credit label.
- Excluded auto-captured rows stay visible: title is struck through and muted, amount is grey, card alpha is lowered, and meta starts with "Not counted · ".
- Row initials are decorative to TalkBack; each row speaks its title, category, full credit amount, date, note and "not counted" state where relevant.
- Empty months show a small card with a clear next step: "Tap Add expense below to log your first one. It takes a few seconds." for the current month, or a pointer to the month arrows for an earlier month.
- Tapping a row opens it for editing.
- Budget and Analytics buttons open their respective screens.

**3. Add or edit expense**

- Fields: Amount (credits), What was it for?, Category chips, Date with Change button, Note (optional).
- Title switches between "Add expense" and "Edit expense"; Delete appears only when editing.
- Date picker opens on the saved date and rejects future dates.
- Checks before saving: title required and up to 80 characters; amount a whole number from 1 to 1,000,000; note up to 200 characters.
- Delete asks for confirmation. Save locks while saving and re-enables with a message on failure.
- **Undo delete:** after a confirmed delete, the list shows `Deleted "<title>"` with an Undo action until the snackbar times out. Undo restores the same Firestore document ID, original form values and `spentOn` date, with a fresh server `createdAt`. Manual rows come back as manual; wallet-captured rows retain `source`, `sourceId` and their excluded/counted choice. The edit screen returns its launch values through an Activity Result so no extra read is needed.
- **Wallet-captured rows only:** an explanatory card titled "Captured from your wallet" appears above the amount. It names the source and gives honest guidance:
  - Marketplace reward: logged as Shopping automatically; change category or amount if needed.
  - Outgoing transfer: logged as Other automatically; sending credits to a friend is not always spending, so untick below to leave it out of totals.
  - A "Count in spending totals" checkbox is checked by default. Unticking stores `excluded = true`; ticking again stores `excluded = false`. The wallet link (`source` and `sourceId`) is preserved.
  - Plain manual rows never show this card or checkbox, and manual saves do not write `excluded`.

**4. Monthly budget**

- Explains the monthly cap, 80%/100% alerts and optional category limits.
- One Monthly budget field plus optional fields for each of the 8 categories. Empty or zero means that bucket has no cap.
- Each cap must be from 0 to 1,000,000 credits; invalid or oversized values are flagged before saving.
- **Consistency check (non-blocking):** after field validation, if an overall monthly budget is set and either (a) a category cap exceeds the monthly budget, or (b) the category caps add up to more than the monthly budget, a dialog titled "Check your budget" lists the specific mismatches and says the budget can still be saved.
  - Buttons: **Review** (dismiss, stay on the form) and **Save anyway** (persist the budget as entered).
  - Warning amounts use whole credits and singular/plural wording ("1 credit", "2 credits").
  - Example: monthly `1,000`, Food cap `1,200`, other caps `700` -> two warnings; limits total `1,900`, which is `900` over.
  - No warnings appear when there is no overall budget, no category caps, or all caps fit inside the monthly cap.
- Saving writes `monthlyBudget`, `categoryBudgets` and server time `updatedAt`, immediately rechecks this month's spending, and returns to the previous screen.

**5. Spending analytics**

- Month pager, hero total, budget share and progress, daily average, projected month end and days left. All spoken/visible credit amounts use "1 credit" or "N credits" via the shared formatter.
- Budget button text is dynamic: **"Set budget"** when the user has neither a monthly nor any category budget; **"Edit budget"** otherwise.
- Suggestions: up to four rule-based tips ordered by urgency, each with a coloured edge (red danger, amber warning, green good news, indigo neutral).
- Category breakdown: coloured bars sorted by amount, with share and amount.
- Six-month chart: ends at the current month; current month dark indigo, older months light indigo.
- Empty states say what to do next: no category rows points to adding an expense from Spending, and no bars in the six-month window says to log expenses for a month or two.
- Month arrows have the same "Previous month" / "Next month" screen-reader labels as Spending.
- Excluded rows are left out of the hero total, budget share, suggestions, category breakdown, previous-month comparison and six-month trend.

### Budget statuses and alerts

| Situation | Status | Progress colour | Phone alert |
| --- | --- | --- | --- |
| No overall budget | No budget | Hidden | None |
| Under 80% used | On track | Green | None |
| 80% to 99% used | Watch out | Amber | Once at 80% when credits remain, with daily allowance |
| Exactly 100% used | Budget used up | Red | Once: all budgeted credits spent |
| Above 100% used | Over budget | Red | Once: budget exceeded, with amount over |

Percentages are rounded **down**, so 499 of 500 credits is 99% used, not 100%. "Over budget" requires spending strictly above the cap. Alerts are stored on-device per user, month and threshold; category-cap crossings also alert once per category per month. Android 13+ needs notification permission, which the app requests.

### Data model

All data is stored in Cloud Firestore under the signed-in user's own account. During local testing it lives in the in-memory Firestore emulator and is discarded when the local emulators stop.

**`expenses/{expenseId}`**

| Field | Type | Meaning |
| --- | --- | --- |
| `userId` | string | Owner's account ID; must equal the signed-in user |
| `title` | string | What it was for, 1 to 80 characters |
| `amount` | integer | Credits spent, 1 to 1,000,000 |
| `category` | string | One of food, transport, books, shopping, events, health, subscriptions, other |
| `note` | string | Optional, up to 200 characters |
| `spentOn` | timestamp | Date the expense belongs to |
| `createdAt` | timestamp | Server time when first saved; immutable |
| `source` | string, optional | manual, marketplace or transfer; missing means manual |
| `sourceId` | string, optional | Wallet ledger entry that caused an auto-captured expense, up to 40 characters |
| `excluded` | boolean, optional | Only on wallet-captured rows (`source` is marketplace or transfer). True means shown in the list but left out of spending totals. Missing/false means counted |

**`budgets/{userId}`**

| Field | Type | Meaning |
| --- | --- | --- |
| `monthlyBudget` | integer | Overall monthly cap, 0 to 1,000,000; zero means not set |
| `categoryBudgets` | map of category key to integer | Optional caps, each 1 to 1,000,000 |
| `updatedAt` | timestamp | Server time of last save |

### Auto-capture and "not counted"

- **Marketplace redemption:** after the wallet transaction succeeds, a Shopping expense is saved with the reward title and price.
- **Outgoing transfer:** after the send succeeds, an Other expense is saved with the recipient's name or email and the amount sent.
- **No double count:** the expense document ID is `auto_` plus the wallet ledger ID. Repeating the same capture overwrites the same document.
- **Wallet first:** the expense write is separate. If logging fails, the payment or redemption still stands and the user can add the expense manually.
- **Only money leaving the wallet is captured.** Attendance rewards and incoming transfers are not expenses.
- **User control:** an auto-captured entry can be edited or deleted without touching the wallet transaction. Its "Count in spending totals" checkbox controls only whether the entry counts in expense analytics; it never moves credits or edits wallet history.

### Local emulator mode (debug builds only)

- `firebase.json` configures local Auth (`127.0.0.1:9099`), Firestore (`127.0.0.1:8080`) and Emulator UI (`127.0.0.1:4000`), with `singleProjectMode: true`.
- `app/src/debug/AndroidManifest.xml` is a debug-only overlay. It sets `android:usesCleartextTraffic="true"`, adds the `com.example.campuspay.USE_LOCAL_EMULATORS` meta-data flag and declares `android.permission.ACCESS_LOCAL_NETWORK`.
- `CampusPayApp` (registered in the main manifest) reads that flag. When true, before any Auth or Firestore use it calls `FirebaseAuth.useEmulator("10.0.2.2", 9099)` and `FirebaseFirestore.useEmulator("10.0.2.2", 8080)`. On first launch of a local-test build it signs out any cached live session once, so an old Google-backed login cannot leak into local testing.
- **Android 17 runtime gate:** the emulator runs Android 17 (API 37) and the app targets API 37. Traffic to the host alias `10.0.2.2` is blocked for the app until `ACCESS_LOCAL_NETWORK` is granted. `MainActivity` requests this permission on first login in debug/local-test mode and then continues sign-in automatically once allowed. The permission is granted on the current emulator install; if app data is cleared, the system prompt appears again when Login is tapped.
- **Release builds** do not include the debug overlay. They have no local-emulator flag, no local-network permission declaration and no cleartext opt-in, so they keep talking to the configured Firebase project.
- **Project label:** the local emulators are started with `--project campuspay-29c8a` only because that is the project namespace already configured for the emulator process. It is an in-memory local namespace on this PC; `useEmulator` redirects the debug client to loopback and nothing is sent to Google or deployed. The live `campuspay-29c8a` project remains untouched and is still not approved for publishing.

### Local demo data

`qa-rules/seed-local-demo.mjs` seeds only the local emulators through their loopback REST APIs:

| Account | Password | Seeded contents |
| --- | --- | --- |
| `arun@campuspay.test` | `campus123` | 800 credits, monthly budget 1,000, category caps set, 8 expenses across 3 months, including a counted marketplace hoodie and an excluded 100-credit transfer to Riya |
| `riya@campuspay.test` | `campus123` | 100 credits, no budget and no expenses, useful for checking empty/no-budget states and as a transfer recipient |

Also seeded: two active marketplace items (Campus hoodie 150 credits, Coffee voucher 50 credits) and one upcoming event. Arun's current-month spending is **530 credits** (120 + 80 + 150 + 180); the 100-credit transfer is visible but "Not counted".

### Privacy and security rules

- Expenses and budgets can be read, created, updated or deleted only by their owner. Admins have no special access to another person's spending.
- Expenses: owner ID matches the signed-in user; server time for `createdAt`; category in the eight keys; amount whole 1 to 1,000,000; title 1 to 80 characters; note up to 200 characters; only allow-listed fields.
- Updates cannot change owner or `createdAt` and cannot add unknown fields.
- `source`, if present, is `manual`, `marketplace` or `transfer`; `sourceId` up to 40 characters if present.
- `excluded`, if present, must be a boolean **and** the row must carry `source: marketplace` or `source: transfer`. Manual rows cannot store it, whether on create or update.
- Budgets accept only `monthlyBudget`, `categoryBudgets`, `updatedAt`; monthly cap whole 0 to 1,000,000; category caps only real category keys, each whole 1 to 1,000,000, at most eight entries.
- `firestore.rules` and `qa-rules/firestore.rules` are byte-for-byte identical (SHA-256 in the readiness doc).

### Code map

| File | Role |
| --- | --- |
| `Expense.java` | One expense, source labels, shared limits; reads/writes optional `excluded` |
| `ExpenseCategory.java` | Eight categories, labels, colours, safe fallback |
| `CreditText.java` | Shared "1 credit" / "N credits" and standalone "1 Credit" / "N Credits" formatting |
| `ExpenseBudget.java` | Overall/category caps and pure `consistencyWarnings(...)` helper |
| `ExpenseRepository.java` | Single load path for list, dashboard, analytics and monitor; loads every user expense with no fixed row cap; idempotent auto-capture |
| `ExpenseAnalytics.java` | Pure maths: totals, pace, projection, allowance, trends, suggestions, budget state; ignores excluded entries |
| `ExpenseAdapter.java` | Expense list rows, singular/plural unit label, muted/struck excluded styling and TalkBack summary |
| `ExpensesActivity.java` + layouts | Spending list; empty-state card, month controls, Activity Result delete Undo snackbar and restore |
| `AddExpenseActivity.java` + `activity_add_expense.xml` | Add/edit form, auto-capture info card and count-in-totals checkbox; delete returns row values for Undo |
| `BudgetActivity.java` + layouts | Budget editor and non-blocking consistency warning dialog |
| `SpendingAnalyticsActivity.java` + layouts | Analytics screen with dynamic Set/Edit budget button and action-oriented empty states |
| `SpendingMonitor.java`, `NotificationHelper.java`, `NotificationTracker.java` | Threshold checks, channel setup, on-device alert deduplication |
| `CampusPayApp.java` | Application entry point; routes debug builds to local Auth/Firestore emulators and clears stale live session once |
| `app/src/debug/AndroidManifest.xml` | Debug-only local-emulator flag, cleartext and local-network permission |
| `MainActivity.java` | Login; requests Android 17 local-network permission in debug/local-test mode |
| `ExpenseAnalyticsTest.java` | 23 JVM unit tests for maths, excluded rows and budget warnings (including singular credit wording) |
| `CreditTextTest.java` | 3 JVM unit tests for singular, plural, grouping and capitalized standalone labels |
| `firestore.rules`, `qa-rules/firestore.rules` | Security rules and identical QA copy |
| `qa-rules/test-rules.mjs` | 33 Firestore emulator checks, including excluded-row rules |
| `qa-rules/seed-local-demo.mjs` | Seeds local Auth + Firestore demo accounts and data over loopback |
| `firebase.json` | Firestore rules/indexes plus local emulator host/ports/UI config |

## 3. What changed in this pass

1. **Debug builds now run fully on local Firebase emulators.** Added Auth + Firestore emulator routing via `CampusPayApp`, debug manifest overlay, local-session reset, local emulator config, Android 17 local-network permission handling and a loopback-only demo seed script. This removes the earlier `PERMISSION_DENIED` wall on the emulator because the debug app no longer talks to the live project.
2. **Fixed wording mismatches.** Dashboard no-budget hint now points to Spending ("No budget yet · open Spending to set one"). Analytics budget button says "Set budget" when no budget exists and "Edit budget" otherwise.
3. **Added non-blocking budget consistency warnings.** `ExpenseBudget.consistencyWarnings` reports category caps above the monthly cap and caps summing above it. Budget editor shows "Check your budget" with Review / Save anyway. Saving is never blocked by these warnings.
4. **Explained auto-captured rows and added opt-out.** Edit screen shows a source-specific "Captured from your wallet" card and "Count in spending totals" checkbox on marketplace/transfer rows only. Excluded rows stay visible, muted and labelled "Not counted", and are ignored by dashboard/Spending/Analytics/monitor totals. Rules allow `excluded` only on wallet-captured rows.
5. **Removed the hidden 500-expense ceiling.** `ExpenseRepository.load` no longer applies `.limit(500)`; it loads every expense for the signed-in user. The comment explains why a fixed unordered cap was unsafe.
6. **Extended tests and docs.** Added 4 JVM tests (61 total at that point) covering excluded-row maths and budget consistency warnings; added 2 rules checks (33 total) for auto-row exclusion and manual-row rejection; refreshed local plan and readiness docs.
7. **Finished the minor-polish list.** Added shared `CreditText` formatting (`1 credit`, `530 credits`, standalone `1 Credit`) and used it for spending totals, budget lines, analytics pace, row units, budget-warning credit nouns, spending notifications and related wallet credit displays. Improved the Spending and Analytics empty states, added month-arrow descriptions, hid decorative row initials from screen readers and added complete row spoken summaries. Added delete Undo: the list restores the same document ID with a fresh server `createdAt`, including wallet-captured rows. Added 4 JVM tests (3 `CreditTextTest`, 1 singular budget-warning case), bringing the suite to 65 with 23 in `ExpenseAnalyticsTest`.

Earlier pass retained: floor percentages, distinct "Budget used up" vs "Over budget", corrected threshold notifications, million-credit input limits, tightened budget category rules and legacy listing-edit fixes.

## 4. Verification

| What was run | Result |
| --- | --- |
| `gradlew.bat testDebugUnitTest assembleDebug --console=plain` | `BUILD SUCCESSFUL`; APK rebuilt 22 Dec 2026 00:16 local |
| Unit tests, all classes | **65 tests, 0 failures, 0 errors, 0 skipped** |
| `ExpenseAnalyticsTest` | **23 tests, 0 failures**, including excluded-row totals/trend and warning cases |
| `CreditTextTest` | **3 tests, 0 failures**, covering `1 credit`, plural/zero, grouping and capitalized labels |
| Firestore rules suite (isolated temp copy, `demo-campuspay`, port 8081) | **33 PASS, 0 FAIL**, exit code 0 (unchanged in this polish pass) |
| Merged debug manifest / APK checks | `.CampusPayApp` present; `USE_LOCAL_EMULATORS=true`; cleartext true; `ACCESS_LOCAL_NETWORK` declared |
| Installation on Pixel_7 | Final debug APK installed over app data; local routing logged |
| Local demo seed | 2 users, 8 expenses, 1 budget, 2 market items, 1 event written via loopback |

### Emulator walkthrough done by hand (ADB + UI hierarchy + screenshots)

- **Login and routing:** fresh app showed login, signed in as Arun against local Auth. Log showed `Using local Firebase emulators at 10.0.2.2`, and only app-UID sockets to `10.0.2.2:9099` and `10.0.2.2:8080` were present. No live backend error.
- **Permission prompt:** revoked `ACCESS_LOCAL_NETWORK`, logged out, logged back in. Android 17 displayed the local-network/nearby-device prompt; tapping **Allow** continued sign-in to Dashboard without a second tap. Permission is now granted.
- **Dashboard (Arun, final build):** wallet "800 Credits"; spending card "530 credits", "of 1,000 credits budgeted · 53% used", "On track". This reflects exclusion of the 100-credit transfer.
- **Spending list (final build):** December 2026 total 530 credits, five rows with a separate singular/plural `tvExpenseUnit` under each amount. Transfer "Sent to Riya" is muted, struck through, grey amount and meta "Not counted · Wallet transfer · Other · 12 Dec 2026 · Split for dinner. Not really spending." Marketplace hoodie remains counted. Month arrows expose `contentDescription` "Previous month" / "Next month"; Next is disabled on the current month. Row descriptions read, for example, "Canteen lunch, Food & drinks, 120 credits, 20 Dec 2026, Rice bowl and juice" and "Sent to Riya, Other, 100 credits, not counted, 12 Dec 2026, Split for dinner. Not really spending." Decorative row initials are marked not important for accessibility.
- **Transfer edit:** tapping the excluded transfer showed "Captured from your wallet", transfer-specific explanation and unchecked "Count in spending totals". Ticking and saving changed list total **530 -> 630** and removed "Not counted"; reopening showed checked. Unticking and saving restored **630 -> 530**, "Not counted" and `excluded=true` in the local Firestore document. `source` and `sourceId` stayed intact. Rules allowed both updates.
- **Marketplace edit:** "Campus hoodie" showed the marketplace-specific explanation and checked checkbox. A manual row ("Canteen lunch") showed no auto-capture card or checkbox.
- **Analytics (Arun, final build):** "530 credits", "of 1,000 credits budgeted · 53% used", "Daily average 24 credits · projected month end 747 credits · 9 days left", button "Edit budget"; suggestions compare 530 with 750 last month; category breakdown excludes the transfer. Moving back to Sep 2026 showed "0 credits", "Nothing logged for this month yet." and the category empty caption "No spending in this month yet. Add an expense from Spending to see the category split." (six-month bars still showed the trailing window's real data).
- **Budget warning:** opened Edit budget, changed Food cap 300 -> 1200 with monthly 1000. Save showed "Check your budget" with both warnings: Food limit 1,200 above the 1,000 monthly budget; category limits total 1,900, 900 over. **Review** dismissed and kept the form; **Save anyway** returned to Analytics and local Firestore held monthly 1000 / food 1200. Re-seeded demo data to restore clean state.
- **No-budget and empty states (Riya):** Dashboard read "No budget yet · open Spending to set one" with "No budget" and "0 credits". Spending showed the empty card "Nothing logged this month yet" with "Tap Add expense below to log your first one. It takes a few seconds." Analytics showed "0 credits", "No budget set", button **"Set budget"**, the no-category caption and "No trend yet. Log expenses for a month or two and the bars will fill in." Verified after the final build.
- **Singular credit check (Riya):** added a 1-credit "Mint" expense; Spending showed "1 credit", row amount `-1` with unit "credit", and row description "Mint, Food & drinks, 1 credit, 22 Dec 2026". The temporary row was removed and demo data re-seeded afterward.
- **Undo delete, manual row:** on clean Arun data, deleted "Canteen lunch" from Edit expense. List total dropped 530 -> 410 credits and local Firestore went from 8 to 7 expense docs. Snackbar read `Deleted "Canteen lunch"` with **Undo**. Tapping Undo restored total 530 and the same `demo_lunch` document ID with title, amount 120, category food, note "Rice bowl and juice", original `spentOn` 2026-12-20T07:30:00Z and a fresh later server `createdAt`.
- **Undo delete, wallet-captured row:** deleted "Sent to Riya" (excluded). Total stayed 530 and Firestore dropped to 7 docs; Undo restored the same `demo_transfer` ID with `source=transfer`, `sourceId=demo-ledger-transfer`, `excluded=true` and its original `spentOn`. The list again showed 530 credits and its "Not counted · Wallet transfer · Other · ..." meta. Demo data re-seeded afterward.
- **Final state:** test rows cleared, demo data re-seeded, signed back in as Arun, app left on Spending December 2026 showing 530 credits, five rows and the "Not counted" transfer. Emulator kept awake (`svc power stayon true` / `stay_on_while_plugged_in=15`, 30-minute screen timeout).

Screenshots captured in the workspace: earlier-pass `cp_dashboard.png`, `cp_analytics.png`, `cp_expenses.png`, `cp_edit_transfer.png`, `cp_budget_warning.png`, `cp_dashboard_no_budget.png`, `cp_analytics_set_budget.png`, `cp_expenses_final.png`; polish-pass `cp_empty_spending.png`, `cp_one_credit.png`, `cp_undo_snackbar.png`, `cp_undo_restored.png`, `cp_undo_excluded.png`, `cp_analytics_wording.png`, `cp_analytics_empty.png`, `cp_analytics_empty_no_data.png`, `cp_spending_final.png`.

### Not yet checked

- **Live Firebase / release build.** Out of scope by instruction. Rules were proven only on the local emulator; release builds still point at the existing configured project and were not run against it.
- **A real 500+ row load on device.** The `.limit(500)` call and constant are removed and code paths were reviewed; unit tests cover maths, not a 500-row UI scroll. Pagination remains later work if needed.
- **Notification delivery by hand.** Threshold logic is unit-tested; the system notification at 80%/100% was not waited for during this quick walkthrough.
- **Fresh install without pre-granted permission** was rehearsed by revoking and re-requesting on the same install, not by wiping all app data. The prompt path is the same.

## 5. Local hand-test path

The emulators and app are already running. On the emulator:

1. You are on **Spending** as Arun, December 2026. Confirm the total is **530 credits** and the last row "Sent to Riya" is greyed/struck with **"Not counted · "**. The row's `-100` is still visible; it just does not count.
2. Tap **Sent to Riya** -> read the "Captured from your wallet" card -> tick **Count in spending totals** -> **Save expense**. List total should become **630 credits** and the row styles return to normal. Tap the row again, untick, save -> back to **530** and "Not counted".
3. Tap **Campus hoodie** -> note the marketplace wording and checked checkbox. Back, tap **Canteen lunch** -> no wallet card, because it is a manual entry.
4. Tap **Budget**. Change Food & drinks limit from 300 to 1200 -> **Save budget** -> warning dialog lists both mismatches -> **Review** keeps the form -> **Save budget** -> **Save anyway** saves despite the warning. (This changes Arun's saved budget; re-run the seed script to restore demo values.)
5. Back to Spending, tap **Analytics & insights** -> button reads **Edit budget** while a budget exists. To see **Set budget**, log out (Profile -> scroll -> Logout) and sign in as Riya (`riya@campuspay.test` / `campus123`); her Dashboard hint and Analytics button show the no-budget wording. Log back in as Arun afterward.
6. Optional new expense: **Add expense**, e.g. amount 40, title "Tea", category Food & drinks, save. It should appear at the top and raise the month total. Tap it -> **Delete expense** -> **Delete**; a `Deleted "Tea"` snackbar appears with **Undo**. Tap **Undo** before it times out and the row returns with a fresh server `createdAt`; let it time out and the row stays deleted. Manual entries never show the count-in-totals card.
7. Polish checks: add a 1-credit expense (amount `1`, title "Mint") and confirm the month total says **"1 credit"** and the row unit says **"credit"**; delete it afterward. For empty states, open Analytics on a month with nothing logged (use the arrows to reach Sep 2026) or sign in as Riya.

Demo creds: `arun@campuspay.test` / `campus123`; `riya@campuspay.test` / `campus123`. Data is in-memory in the local emulators; if they restart, run `node qa-rules\seed-local-demo.mjs` again. See the readiness doc for restart commands.

## 6. To go live later (not done)

1. Get explicit confirmation of the Firebase project to publish to. Do not publish to `campuspay-29c8a` by default.
2. Back up that project's live rules, confirm the rules file hash matches the tested copy, and deploy only `firestore:rules` to the confirmed target. No deploy has been run for this pass.
3. Release builds still need to be tested against the confirmed backend; this debug build's emulator routing is deliberately debug-only.
4. When the local demo looks right, decide separately whether to commit/push the existing uncommitted work. Nothing has been committed or pushed.
