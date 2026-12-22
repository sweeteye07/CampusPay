<div align="center">

<img src="docs/assets/banner.png" alt="CampusPay: Participate. Earn. Engage." width="100%" />

<h3>A closed-loop campus wallet that rewards students for showing up.</h3>

<p>
  <a href="https://github.com/sweeteye07/CampusPay/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/sweeteye07/CampusPay?style=for-the-badge&color=4F46E5&label=release" /></a>
  <a href="https://github.com/sweeteye07/CampusPay/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/sweeteye07/CampusPay/total?style=for-the-badge&color=7C3AED" /></a>
  <img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-14B8A6?style=for-the-badge&logo=android&logoColor=white" />
</p>
<p>
  <img alt="Java" src="https://img.shields.io/badge/Java-11-F59E0B?style=flat-square&logo=openjdk&logoColor=white" />
  <img alt="Firebase" src="https://img.shields.io/badge/Firebase-Auth%20%7C%20Firestore-FFCA28?style=flat-square&logo=firebase&logoColor=black" />
  <img alt="Material 3" src="https://img.shields.io/badge/UI-Material%203-4F46E5?style=flat-square&logo=materialdesign&logoColor=white" />
  <img alt="ZXing" src="https://img.shields.io/badge/QR-ZXing-12142B?style=flat-square" />
</p>

<a href="https://github.com/sweeteye07/CampusPay/releases/latest">
  <img alt="Download the APK" src="https://img.shields.io/badge/Download-APK-4F46E5?style=for-the-badge&logo=android&logoColor=white" height="44" />
</a>

<p><sub>Android 7.0 or newer. Open the file on your phone and allow "Install unknown apps" when asked.</sub></p>

</div>

---

## What is CampusPay?

CampusPay connects campus life to a small digital economy. Students **earn Campus Credits** by attending events, **spend** them on rewards in the campus marketplace, **send** them to friends, and **track** their own spending against a monthly budget.

It is a college project: there is **no real money**, no bank accounts, UPI or payment gateways. Credits only exist inside the app.

```mermaid
flowchart LR
    A[Organizer publishes event] --> B[Student registers]
    B --> C[Student attends]
    C --> D[Organizer scans student QR]
    D --> E[Credits awarded]
    E --> F[Redeem in marketplace]
    E --> G[Send to a friend]
    F --> H[Pick up at the counter with an order QR]
```

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/assets/screenshots/login.png" width="200" /><br /><sub><b>Sign in</b></sub></td>
    <td align="center"><img src="docs/assets/screenshots/dashboard.png" width="200" /><br /><sub><b>Dashboard</b></sub></td>
    <td align="center"><img src="docs/assets/screenshots/events.png" width="200" /><br /><sub><b>Campus events</b></sub></td>
    <td align="center"><img src="docs/assets/screenshots/my_qr.png" width="200" /><br /><sub><b>Attendance QR</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/assets/screenshots/marketplace.png" width="200" /><br /><sub><b>Rewards marketplace</b></sub></td>
    <td align="center"><img src="docs/assets/screenshots/history.png" width="200" /><br /><sub><b>Credit history</b></sub></td>
    <td align="center"><img src="docs/assets/screenshots/expenses.png" width="200" /><br /><sub><b>Spending tracker</b></sub></td>
    <td align="center"><img src="docs/assets/screenshots/analytics.png" width="200" /><br /><sub><b>Budget analytics</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/assets/screenshots/my_events.png" width="200" /><br /><sub><b>My events</b></sub></td>
    <td align="center"><img src="docs/assets/screenshots/notifications.png" width="200" /><br /><sub><b>Notifications</b></sub></td>
    <td align="center"><img src="docs/assets/screenshots/profile.png" width="200" /><br /><sub><b>Profile and activity</b></sub></td>
    <td></td>
  </tr>
</table>

## Features

| Feature | What it does |
|---|---|
| **Campus events** | Browse events with credit rewards, registration deadlines, seat limits, departments and audience tags (Must Join, Highly Suggested, Open for All). |
| **QR attendance** | Each student shows a personal QR. Organizers scan it, confirm the name and award the event's credits in one step. Rewards can't be claimed twice. |
| **Peer transfers** | Send credits to another student by email; the Receive screen shows your email to share. Both sides get a history entry. |
| **Rewards marketplace** | Staff list rewards with price and stock. Students redeem them and collect at the counter by showing an order QR. |
| **Spending tracker** | Log everyday spending by category. Redemptions and transfers are captured automatically, and deletes can be undone. |
| **Budgets and analytics** | Monthly budget with per-category caps, 80% and over-budget warnings, trends and suggestions. |
| **Notifications** | New events, new rewards, credits received and event reminders in one place. |
| **Profile** | Events registered and attended, credits earned and spent, and attendance rate. |

## Roles

Everyone signs up as a student. Other roles are assigned by hand in the Firebase console (`users/{uid}.role`).

| Role | Can do |
|---|---|
| **Student** | Register for events, show an attendance QR, send and receive credits, redeem rewards, track spending |
| **Staff / organizer** | Create and manage their own events and rewards, scan attendance and pickup QRs for their own listings |
| **Vendor** | Shop counter: scan pickup QRs, hand over any order, see order history. No wallet actions |
| **Admin** | Everything above, for any event, reward or order |

## Security

All rules live in [`firestore.rules`](firestore.rules) and run on the Firebase server, so a modified app can't get around them.

- **Balances** only change through three checked paths: a verified attendance award, a matched transfer, or an exact-price redemption.
- **Ledger entries** must match the balance change made in the same transaction.
- **Event seats** are only taken by the student's own registration, and never beyond capacity or after the deadline.
- **Marketplace stock** only goes down when a student pays the item's price.
- **Attendance credits** are only awarded once per student per event, and only after the event has started.
- **Spending data and budgets** are private to their owner.

The rules were tested with a full simulated campus session (8 students, an admin, an organizer and a vendor): 135 checks passed, including 45 tampering attempts that were all blocked.

## Tech stack

| Layer | Technology |
|---|---|
| App | Java 11, Android SDK (min 24, target 37), Material 3 |
| Auth | Firebase Authentication (email and password) |
| Database | Cloud Firestore with server-side security rules |
| QR | ZXing Android Embedded |
| Local testing | Firebase Emulator Suite (Auth + Firestore) |

```mermaid
flowchart TB
    App[Android app<br/>Java activities + XML layouts] --> Auth[Firebase Auth]
    App --> FS[(Cloud Firestore)]
    FS --- Rules{{firestore.rules}}
```

<details>
<summary><b>Firestore collections</b></summary>

| Collection | Holds |
|---|---|
| `users` | Name, email, role, credit balance |
| `events` | Title, credits, date, start time, deadline, capacity, seat count, department, audience |
| `registrations` | `{userId}_{eventId}`: one per student per event |
| `attendance` | `{userId}_{eventId}`: verified attendance and credits awarded |
| `transactions` | Credit ledger: earn, transfer in/out, spend |
| `market_items` | Rewards with price, stock and visibility |
| `redemptions` | Orders: pending until handed over at the counter |
| `expenses` | Private spending entries |
| `budgets` | Private monthly budget and category caps |

</details>

## Getting started

### Install the app

Download the latest APK from [Releases](https://github.com/sweeteye07/CampusPay/releases/latest) and open it on an Android phone.

### Build from source

Requirements: Android Studio, JDK 11+, the Android SDK, and a Firebase project with Email/Password sign-in enabled (`app/google-services.json`).

```powershell
.\gradlew.bat assembleDebug        # debug APK in app/build/outputs/apk/debug/
.\gradlew.bat testDebugUnitTest    # JVM unit tests
```

### Try it locally without touching live Firebase

Debug builds talk to the Firebase emulators on your computer instead of the live project.

```powershell
firebase.cmd emulators:start --only auth,firestore --project campuspay-29c8a
node qa-rules/seed-local-demo.mjs
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Demo logins: `arun@campuspay.test` and `riya@campuspay.test`, password `campus123`.

### Deploy the rules

```powershell
firebase deploy --only firestore:rules,firestore:indexes
```

## Project structure

```
CampusPay/
├── app/src/main/java/com/example/campuspay/   # Activities, adapters, models, helpers
├── app/src/main/res/                          # Layouts, drawables, adaptive icon
├── app/src/test/                              # JVM unit tests
├── docs/                                      # Design notes, deployment checklist, README art
├── qa-rules/                                  # Local demo seed script
├── firestore.rules                            # Server-side security rules
└── firestore.indexes.json                     # Composite indexes
```

More detail: [design notes](docs/expense-tracker/PLAN_AND_DESIGN.md) and [deployment checklist](docs/expense-tracker/DEPLOYMENT_READINESS.md).

## Roadmap

- [x] Events, registration and QR attendance
- [x] Peer transfers and credit history
- [x] Rewards marketplace with counter pickup
- [x] Spending tracker, budgets and analytics
- [x] Roles for staff, vendors and admins
- [ ] Move reward issuing to a Cloud Function
- [ ] Achievements and badges
- [ ] Admin web dashboard

<div align="center">

---

<sub><b>CampusPay</b> · Participate. Earn. Engage.</sub>

</div>
