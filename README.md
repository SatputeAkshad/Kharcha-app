<h1 align="center">Kharcha</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.2">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0 and newer">
  <img src="https://img.shields.io/badge/VERSION-0.6.1-FFD23F?style=for-the-badge&labelColor=0E0E0F" alt="Version 0.6.1">
  <img src="https://img.shields.io/badge/SYNC-Supabase-3ECF8E?style=for-the-badge&labelColor=0E0E0F" alt="Optional sync with Supabase">
</p>

<p align="center"><img src="docs/images/banner.png" alt="Kharcha: track your expenses, your cash, and who owes you" width="100%"></p>

**Kharcha** by [SatputeAkshad](https://github.com/SatputeAkshad). *Kharcha* (खर्चा) is Hindi for "expense".

## What is it?

A fast, private expense tracker for Android with a dark neo-brutalist look and four home-screen widgets, so you can check your balance or log a spend without opening the app. It keeps your bank / UPI balance and your **cash** separate, lets you **split a bill** with friends and sends them a **reminder** to pay you back, and can show your spending by week, month or year and export it to **Excel**.

Everything is stored on your phone and works offline. There are no ads and no tracking. If you want, you can also create an account to back up your entries online and sync them between devices.

> [!NOTE]
> This is a personal project and still early (version 0.6.1). It has been installed and used on a Pixel 10a, but expect rough edges. The iPhone app in [`ios`](ios) is a separate, older version that has never been run on a device.

## Screenshots

The images are renders of the app's design (same colours, fonts, layout and example data), not captures from a phone. The HTML they come from is in [`docs/mockups`](docs/mockups).

| Home | Add expense | Cash |
|:---:|:---:|:---:|
| <img src="docs/images/home.png" width="250" alt="Home with balance, cash in hand, owed total and budget bar"> | <img src="docs/images/add.png" width="250" alt="Add screen with Paid with Bank or Cash, categories, a note and a number pad"> | <img src="docs/images/cash.png" width="250" alt="Cash tab with cash in hand, set cash, withdraw from bank and a list of cash entries"> |

| Split a bill | The reminder | Backup and sync |
|:---:|:---:|:---:|
| <img src="docs/images/split.png" width="250" alt="Split mode with friends, each one's share, reminder time and your name"> | <img src="docs/images/reminder.png" width="250" alt="The reminder notification and the message that opens ready to send"> | <img src="docs/images/account.png" width="250" alt="Account screen showing who is signed in and a Sync now button"> |

| Lent to someone | Owed to you | Reports and export |
|:---:|:---:|:---:|
| <img src="docs/images/lent.png" width="250" alt="Lent mode: amount, who owes you, and when to remind you"> | <img src="docs/images/owed.png" width="250" alt="People who owe you money, with Send reminder and Mark as received buttons"> | <img src="docs/images/report.png" width="250" alt="Reports by week, month or year with a category breakdown and an export button"> |

| History | Home-screen widgets |
|:---:|:---:|
| <img src="docs/images/history.png" width="250" alt="History grouped by day with a daily spending total"> | <img src="docs/images/widgets.png" width="250" alt="The four home-screen widgets"> |

## Features

- Fast entry
  - A large number pad, a category, and one tap to save. Two taps from a widget.
  - Expenses and income, with decimals up to 2 places. The save button shows what you're saving, for example `Save −₹450`.
  - Built-in categories (Food, Travel, Bills, Shop, Health, Fun, Rent, Other for expenses; Salary, Freelance, Gift, Other for income)
  - Your own categories: tap **+ New**, long-press one to remove it
  - An optional note on every entry
- Cash section
  - Cash has its own balance, apart from your bank / UPI balance
  - Pick **Paid with: Bank / UPI or Cash** on every expense and income
  - The **Cash** tab shows cash in hand and a list of cash entries only
  - **Set cash** to say how much you have, **Withdraw from bank** to move money into cash (not counted as spending)
  - Cash still counts in History, the budget, Reports and the Excel file
- Split a bill with friends
  - Choose **Split**, enter the total you paid, add friends **From contacts** or **Type a name**
  - Split equally, with or without you. Your share is a normal expense and each friend's share is saved as money owed to you
  - The contact picker only hands over the one contact you tap, so Kharcha never reads your address book
  - Pick when to remind them: tomorrow, in 3 days, in 1 week, or never
- Reminders to get your money back
  - At 9 AM you get a notification. Tapping it opens your messages with the text ready to send to that friend's number: "This is a reminder from Kharcha app: you have to return ₹300 to <your name>."
  - Nothing is sent until you tap send
  - **Send reminder** on any person in the **Owed** tab, any time
  - Still owed? You're reminded again every morning until you mark it received
- Lent (paying for one person)
  - Any name, a reminder time, and a balance that drops right away
  - **Mark as received** returns the money to your balance and stops the reminders
  - Lent money isn't counted as your own spending
- Balance and budget
  - **Set balance** records the difference as an "Adjust" entry, so history still adds up
  - Spent today, and a monthly budget bar that turns red past 85%
- History and reports
  - History grouped by day (Today, Yesterday, `16 Dec`) with each day's spending
  - Reports for the week, month or year: spent, income, net, a category breakdown and the six periods before
- Export to Excel
  - One `.xlsx` file with the sheets Transactions, Weekly, Monthly, Yearly, By category and Owed
  - Opens in Excel, Google Sheets or LibreOffice. Amounts are real numbers, and Transactions has a "Paid with" column
- Accounts, backup and sync (optional)
  - Sign up with an email and password in the app (Home, then **Account**)
  - Every entry, loan, budget and category is copied online in the background and appears on any device you sign in on
  - Works offline. Changes made without internet upload when you're back online
  - Each person only sees their own data (row-level security on every table)
  - If the same entry changed on two devices, the newest change wins
- Home-screen widgets
  - Balance 2×2: balance, cash in hand and today's spend
  - Add 2×2: a big **+**
  - Dashboard 4×2: balance, cash in hand, the budget bar and **Expense** / **Income** buttons
  - Quick add 4×1: **Food**, **Travel**, **Shop** and **+**
- Indian rupee formatting
  - Lakh and crore grouping, for example ₹1,25,000.50
  - Money is stored as whole paise, so there are no rounding errors
- Your data stays yours
  - Kept in a local database on your phone until you delete it
  - No ads and no tracking. The only internet use is syncing with your own Supabase project after you sign in

> [!NOTE]
> Android 13 and newer asks for notification permission the first time you set a reminder. Reminders can arrive a little late if battery saver is on.

## Install on your phone

1. Copy the APK to your phone (USB, Google Drive, or send it to yourself).
2. Open it from Files. When Android asks, allow installs from that app.
3. If Play Protect warns about it, tap **More details**, then **Install anyway**. The warning appears because this is a debug build that isn't from the Play Store.

To update, install the new APK over the old one. Your data is kept, as long as the app was built on the same computer (the same debug signing key). Don't uninstall first.

## Build it

You need **JDK 17** and the **Android SDK** with platform 36. Android Studio is not required.

1. Create `local.properties` in the project root that points at your SDK:
   ```
   sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
   ```
2. Build a debug APK:
   ```
   .\gradlew.bat assembleDebug
   ```
   On macOS or Linux use `./gradlew assembleDebug`.
3. The APK is at `app/build/outputs/apk/debug/app-debug.apk`.

## Turn on accounts and online backup (optional)

You need a free [Supabase](https://supabase.com) account. This takes about ten minutes, once.

1. Create a **New project**. Pick a region near you (for India, Mumbai) and save the database password somewhere safe.
2. Open **SQL Editor**, choose **New query**, paste the whole of [`supabase/schema.sql`](supabase/schema.sql) and press **Run**. It creates the tables and the privacy rules, and it is safe to run again after an update.
3. Optional: under **Authentication, then Sign In / Providers, then Email**, turn off **Confirm email** if your project has that switch. If it stays on, new accounts click a link in an email before they sign in.
4. Open **Project Settings, then API**. Copy the **Project URL** and the **anon / publishable** key. This key is meant to be public. **Never** use the `service_role` or secret key in the app.
5. Choose one:
   - **Baked into the app** (so everyone you share the APK with can create their own account): add two lines to `local.properties` (this file is not committed to git) and rebuild.
     ```
     supabase.url=https://YOUR-PROJECT.supabase.co
     supabase.anonKey=YOUR-ANON-OR-PUBLISHABLE-KEY
     ```
   - **Typed on the phone:** open **Account** and type the URL and key into the **Connect** form. They are kept only on that phone.
6. Open **Account**, create an account, and your entries start syncing.

Without a project the app builds and works exactly as before, with no online backup.

> [!NOTE]
> Friends' phone numbers you add for reminders are part of what syncs, so they are stored in your Supabase project too. Only the signed-in account that added them can read them.

## Design

Dark neo-brutalist: a near-black background, cream borders, hard offset shadows, a yellow accent, a wide heavy heading font (Unbounded) and a monospace body font (Space Mono). Red marks expenses and green marks income.

- Plain, sentence-case words. An action has the same name everywhere it appears.
- One type scale, with nothing smaller than 12sp.
- Anything tappable that isn't a button is yellow and underlined.
- Touch targets are at least 48dp, and tappable parts announce themselves to screen readers.
- Motion only when you act: buttons press into their shadow, keys flash yellow, and the balance counts to its new value.

Android widgets can't use custom fonts and clip anything drawn outside their bounds, so the widgets use a plain monospace font and a flat border instead of a hard shadow.

## Tech stack

| Part | Choice |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose (Material 3 for dialogs) |
| Storage | Room (SQLite), database version 5 with migrations from version 1 |
| Widgets | Jetpack Glance |
| Reminders | WorkManager and notifications |
| Excel export | A small built-in `.xlsx` writer (no extra library) |
| Accounts and sync | Supabase (Postgres, email sign-in, row-level security) over its REST API, optional |
| Build | Gradle 8.13, Android Gradle Plugin 8.13, Kotlin 2.2.20, KSP |
| Min / target SDK | 26 (Android 8.0) / 36 |

## Project structure

```
app/src/main/java/com/kharcha/app/
├── MainActivity.kt      Entry point; opens the Add or Owed screen from widgets and notifications
├── MainVm.kt            ViewModel: entries, loans, budget, categories, split, export, account
├── Money.kt             Rupee formatting and parsing (money is stored in paise)
├── data/
│   ├── Db.kt            Room entities (Txn, Loan), DAOs, database and migrations
│   ├── Repo.kt          Add / remove, cash, withdraw, split, lend / receive, budget, totals
│   ├── Report.kt        Week / month / year summaries and the sheets for the Excel file
│   └── Xlsx.kt          Minimal .xlsx writer
├── reminder/
│   └── Reminders.kt     Scheduling the reminder and the ready-to-send message
├── sync/
│   └── Sync.kt          Supabase connection, sign-in and two-way sync
├── ui/
│   ├── Theme.kt         Colours, fonts, hard-shadow modifier, buttons
│   └── Screens.kt       Home, Add (Expense, Income, Lent, Split), History, Cash, Owed, Reports, Account
└── widget/
    └── Widgets.kt       The four Glance widgets
app/src/main/res/        Fonts, launcher icon, widget definitions
app/src/test/            A test that writes a sample Excel file
supabase/schema.sql      The tables and privacy rules to run once in your Supabase project
ios/                     The separate iPhone app (SwiftUI and WidgetKit)
docs/                    README images and the HTML they are rendered from
```

**How money is stored:** amounts are whole numbers of paise (₹1 = 100 paise). Negative means money out and positive means money in. Lent money, repayments, transfers to cash and balance adjustments have their own categories, so they don't count as spending or income.

## Roadmap

- Separate bank accounts and wallets, not just cash
- Search, and editing an existing entry
- Unequal splits and a "who owes what" summary per friend
- Recurring expenses
- Budgets per category
- Import from an Excel or CSV file
- App lock (fingerprint or PIN)
- Partial repayments for money you lent
- Sync, cash and split for the iPhone app
- Real device screenshots in this README
- Release signing and a smaller release build

## Licence and credits

- Fonts: [Unbounded](https://fonts.google.com/specimen/Unbounded) and [Space Mono](https://fonts.google.com/specimen/Space+Mono), both under the SIL Open Font License.
- Visual style inspired by the Daakly app. No Daakly artwork or code is used.
- No licence has been chosen for the code yet. Until one is added, all rights are reserved by the author.
