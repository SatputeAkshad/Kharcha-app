# Kharcha

A fast, private expense tracker for Android, with home-screen widgets and a dark neo-brutalist look.

*Kharcha* (खर्चा) is Hindi for "expense". Everything is stored on your phone. There is no account, no ads, and the app never asks for internet access.

> **Status:** early version (0.1.0). It builds and the code is complete, but it has had limited testing on real devices. Expect rough edges.

## Features

- **Quick add:** enter an amount on a big number pad, pick a category, save. Works for both expenses and income.
- **Live balance:** your current balance is always on the Home screen, along with today's spend.
- **Monthly budget:** a bar fills as you spend this month. Tap it to change the budget (default ₹25,000). It turns red past 85%.
- **History:** every entry, newest first, with delete (asks for confirmation).
- **Indian rupee formatting:** amounts use lakh/crore grouping, for example ₹1,25,000.50.
- **Categories:**
  - Expense: Food, Travel, Bills, Shop, Health, Fun, Rent, Other
  - Income: Salary, Freelance, Gift, Other
- **Offline and private:** data lives in a local database on the device.

## Home-screen widgets

Four widgets, so you can check your balance or log a spend without opening the app. They refresh as soon as you save, delete or change the budget, and also about every 30 minutes (Android's minimum for the two balance widgets).

| Widget | Size | What it does |
|---|---|---|
| Balance | 2×2 | Balance and today's spend. Tap to open the app. |
| Add | 2×2 | A big **+**. Tap to open the Add screen with the number pad ready. |
| Dashboard | 4×2 | Balance, month-budget bar, and **− Expense** / **+ Income** buttons that open the Add screen. |
| Quick add | 4×1 | **Food**, **Travel**, **Shop** and **+** chips. Each opens the Add screen with that category already picked. |

To add one: long-press an empty spot on the home screen, tap **Widgets**, find **Kharcha**, and drag it out.

## Design

The look is dark neo-brutalist: near-black background, cream borders, hard offset shadows, a yellow accent, a wide heavy heading font (Unbounded) and a monospace body font (Space Mono). Red marks expenses and green marks income.

Android widgets cannot use custom fonts and clip anything drawn outside their bounds, so the widgets use a plain monospace font and a flat cream border instead of a hard shadow.

## Tech stack

| Part | Choice |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose (Material 3 for dialogs) |
| Storage | Room (SQLite) |
| Widgets | Jetpack Glance |
| Build | Gradle 8.13, Android Gradle Plugin 8.13, Kotlin 2.2.20, KSP |
| Min / target SDK | 26 (Android 8.0) / 36 |

## Project structure

```
app/src/main/java/com/kharcha/app/
├── MainActivity.kt      Entry point; handles "open Add screen" requests from widgets
├── MainVm.kt            ViewModel: transaction list, budget, add/remove
├── Money.kt             Rupee formatting and parsing (money is stored in paise)
├── data/
│   ├── Db.kt            Room entity (Txn), DAO and database
│   └── Repo.kt          Add/remove, budget, today/month totals, widget refresh
├── ui/
│   ├── Theme.kt         Colours, fonts, hard-shadow modifier, yellow button
│   └── Screens.kt       Home, Add, History, nav bar, budget dialog
└── widget/
    └── Widgets.kt       The four Glance widgets and their receivers
app/src/main/res/        Fonts, launcher icon, widget size definitions
```

**How money is stored:** amounts are whole numbers of paise (₹1 = 100 paise), so there are no floating-point rounding errors. Negative means expense and positive means income.

## Build it

You need **JDK 17** and the **Android SDK** with platform 36 installed. Android Studio is not required.

1. Create a file named `local.properties` in the project root that points at your SDK:
   ```
   sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
   ```
   (Android Studio writes this file for you when you open the project.)
2. Build a debug APK:
   ```
   .\gradlew.bat assembleDebug
   ```
   On macOS or Linux use `./gradlew assembleDebug`.
3. The APK is at `app/build/outputs/apk/debug/app-debug.apk`.

## Install on your phone

1. Copy the APK to your phone (USB, Google Drive, or send it to yourself as a document).
2. Open it from Files. When Android asks, allow installs from that app.
3. If Play Protect warns about it, tap **More details**, then **Install anyway**. The warning appears because this is a debug build that isn't from the Play Store.

## Roadmap

Ideas, roughly in order:

- Separate accounts (cash, bank, wallet) with transfers
- Notes on entries, and search
- Recurring expenses and reminders
- Charts and a category breakdown (Stats tab)
- Budgets per category
- Backup and restore, and CSV export
- App lock (fingerprint or PIN)
- Streaks and badges for logging every day
- Preset amounts for the quick-add widget chips
- Release signing and a smaller release build

## Licence and credits

- Fonts: [Unbounded](https://fonts.google.com/specimen/Unbounded) and [Space Mono](https://fonts.google.com/specimen/Space+Mono), both under the SIL Open Font License.
- Visual style inspired by the Daakly app. No Daakly artwork or code is used.
- No licence has been chosen for the code yet. Until one is added, all rights are reserved by the author.
