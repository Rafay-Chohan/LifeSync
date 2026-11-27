# LifeSync

**Tasks, budget and journal — in one place.**

LifeSync is an Android app that brings everyday organisation together: what you need to do, where your money goes, and what's on your mind. Version 2.0 is a complete redesign on Material 3 with live sync, a home-screen dashboard and widgets.

Built in **Java** for **Android 7.0+** with **Firebase** (Google sign-in + Cloud Firestore).

---

## Features

### Home
- Greeting and a glance at **this month's spending** against your income.
- **Today**: what's pending and overdue, with the next tasks due.

### Tasks
- **All / To do / Completed**, grouped into Overdue · Today · Tomorrow · Upcoming · No due date.
- Due date **and** time (Material date and time pickers), priority (None → Highest), duration.
- Tap the circle to complete (with **Undo**), swipe left to delete (with **Undo**).

### Budget
- Filter by **This month · Last month · 3 months · This year · Custom range**.
- **Income · Spent · Saved** for the selected range (monthly income is prorated to the range).
- Expenses grouped by day with category icons; add/edit in a bottom sheet.
- 16 categories (Food, Bills & utilities, Investments, Rent, Games, …).

### Analytics
- Category donut with a ranked breakdown, comparison with the previous period.
- Daily average, number of expenses, biggest expense, savings rate.
- Spending over time (daily or monthly bars), largest expenses and plain-language insights.

### Journal
- Search, entries grouped by month, full-screen editor that saves automatically.
- Optional **journal lock** with fingerprint, face or the phone's screen lock.

### Profile & settings
- Appearance: System / Light / Dark.
- Journal lock, daily task reminder (on/off + time), notification status.
- App version with an "update available" notice.

### Reminders & widgets
- **Daily reminder**: one summary notification at your chosen time, only when something is due today or overdue. Uses a single inexact alarm per day (battery-friendly, no special permissions).
- **Widgets**: *Tasks* (open tasks, overdue first, **+** to add) and *This month* (spent vs income, **+** to log an expense). They refresh when your data changes.

---

## Screenshots

Design mockups live in [`mockups/`](mockups/).

---

## Tech

| | |
|---|---|
| Language | Java 17 (desugared for older Android) |
| UI | XML views, Material Components 3, ViewPager2, RecyclerView + DiffUtil |
| Architecture | Repository (live Firestore listeners) → ViewModel (LiveData) → Fragment |
| Auth | Firebase Authentication, Google sign-in via Credential Manager |
| Data | Cloud Firestore (offline cache built in) |
| Charts | MPAndroidChart |
| Images | Glide |
| Build | Gradle 8.14, Android Gradle Plugin 8.11, compile/target SDK 36, min SDK 24 |

---

## Getting started

1. **Requirements:** Android Studio 2025.1 or newer (uses its bundled JDK 21).
2. **Clone** and open the project folder in Android Studio, then let Gradle sync.
3. **Firebase config:** `app/google-services.json` connects the app to the LifeSync Firebase project. To use your own project, replace it with the file from *Firebase console → Project settings → Your apps*.
4. **Google sign-in on your machine:** add your debug key's SHA-1 in *Firebase console → Project settings → your Android app → Add fingerprint*:
   ```bash
   ./gradlew signingReport
   ```
   Without it, sign-in fails with error 10.
5. **Run** on an emulator or device, or build an APK:
   ```bash
   ./gradlew assembleDebug
   ```
   Output: `app/build/outputs/apk/debug/app-debug.apk`.
6. **Tests:**
   ```bash
   ./gradlew testDebugUnitTest
   ```

---

## App size

Release APKs, measured with `tools/apk-size/size_report.py`:

| Version | Release APK | Code | Resources |
|---|---|---|---|
| 1.x | 25.1 MB | 16.3 MB | 2.1 MB |
| 2.0 | **4.0 MB** | 2.4 MB | 1.3 MB |

2.0 removes an unused Google Cloud/Dialogflow library and turns on R8 code + resource shrinking for release builds (library translations are limited to English and Urdu). To check after changes:

```bash
./gradlew assembleRelease && python3 tools/apk-size/size_report.py
```

---

## Data & compatibility

- Each user can only read and write their own data (Firestore security rules).
- 2.0 reads and writes the **same documents and fields** as earlier versions, so people on older app versions keep working alongside 2.0.
- Settings such as theme, journal lock and reminder time are stored **on the device only**.
- `tools/firestore-backup/` contains a read-only export script and a dry-run-by-default restore script for maintainers (requires a Firebase service-account key, which must never be committed).

---

## Project structure

```
app/src/main/java/com/example/lifesync/
├── core/        shared helpers: auth, dates, money, theme, settings, journal lock, swipe/undo
├── data/        models + repositories (Tasks, Expenses/Income, Journal)
├── notify/      daily reminder scheduling and notification
├── widget/      expense widget + widget helpers
├── ui/
│   ├── home/      Home dashboard
│   ├── tasks/     Tasks screen + sheet
│   ├── budget/    Budget screen + expense/income sheets
│   ├── analytics/ Analytics screen + report maths
│   └── journal/   Journal list + editor
├── MainActivity, SignIn, ProfileFragment
└── TaskWidget, TaskRemoteViews*, DailyNotificationReceiver
```

---

## Contributors

Rafay Chohan · Zophiel Suleman

## License

See [LICENSE](LICENSE).
