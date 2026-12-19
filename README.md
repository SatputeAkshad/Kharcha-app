# Kharcha

A fast, private expense tracker for Android, with home-screen widgets and a dark neo-brutalist look.

*Kharcha* (खर्चा) is Hindi for "expense". Everything is stored on your phone. There are no ads and no tracking, and it works fully offline. If you want, you can also sign in to your own free Supabase database to back up your entries and sync them between devices (see Backup and sync).

> **Status:** version 0.3.0. It builds and has been installed and tried on a Pixel 10a, but it is still early. Expect rough edges.

## Screenshots

The images below are renders of the app's design (same colours, fonts, layout and example data), not captures from a phone. The HTML they are rendered from is in [`docs/mockups`](docs/mockups).

| Home | Add expense | Lent to someone |
|:---:|:---:|:---:|
| <img src="docs/images/home.png" width="250" alt="Home screen with balance, set-balance button, owed total and budget bar"> | <img src="docs/images/add.png" width="250" alt="Add screen with amount, categories including a custom one, a note field and number pad"> | <img src="docs/images/lent.png" width="250" alt="Lent mode: amount, who owes you, and when to remind you"> |

| Owed to you | Reports and export | History |
|:---:|:---:|:---:|
| <img src="docs/images/owed.png" width="250" alt="List of people who owe you money with Received buttons"> | <img src="docs/images/report.png" width="250" alt="Reports by week, month or year with a category breakdown and an export button"> | <img src="docs/images/history.png" width="250" alt="History screen with all entries and delete buttons"> |

### Home-screen widgets

<img src="docs/images/widgets.png" width="320" alt="The four home-screen widgets: balance, add, dashboard and quick add">

## Features

### Logging money
- **Fast entry:** type an amount on a large number pad, pick a category, tap save. Two taps from a widget. Each key flashes yellow and gives a small haptic tick when pressed.
- **Expenses and income:** a toggle at the top of the Add screen switches between them.
- **Built-in categories:**
  - Expense: Food, Travel, Bills, Shop, Health, Fun, Rent, Other
  - Income: Salary, Freelance, Gift, Other
- **Custom categories:** tap **+ New** in the category grid to add your own (up to 10 letters), for expenses or income. Long-press a custom category to remove it. Old entries keep the name.
- **Notes:** add an optional note to any expense or income, such as "Lunch with team". It shows in History and in the Excel file.
- **Decimal amounts:** up to 2 decimal places and 8 digits. The amount shrinks to fit.
- **The save button shows what you're saving**, for example `SAVE −₹450`, and stays disabled until the amount is above zero.

### Setting your balance
Tap **Set balance** on the Home card and type the amount you actually have right now. Kharcha saves the difference as an "Adjust" entry, so your history still adds up. Adjustments are not counted as spending or income.

### Paying for someone else (Lent)
Choose **Lent** on the Add screen when you pay for someone and want the money back.
- Type **any name** you like. Names you've used before appear as one-tap chips.
- Pick when to be reminded: **Tomorrow**, **In 3 days**, **In 1 week**, or **Never**.
- Your balance drops straight away, and the amount shows up under **Owed to you** on Home and in the **Owed** tab.
- At **9 AM on the reminder day** you get a notification: "Collect your money: Rahul owes you ₹1,500". Tap it to open the Owed tab. If the money is still owed, it reminds you again every morning until you mark it received.
- When your friend pays you back, tap **Mark as received**. The amount returns to your balance, the reminder stops, and the person moves to **Settled**.
- Money lent is not counted as your own spending in budgets and reports.

Android 13 and newer will ask for notification permission the first time you set a reminder. Reminders can arrive a little late if battery saver is on.

### Seeing where you stand
- **Live balance** on the Home screen, always up to date.
- **Today's spend** shown under the balance.
- **Budget bar:** fills as you spend this month. It turns red once you pass 85% of the budget. Tap it to change the budget (default ₹25,000).
- **Recent entries** on Home, with a **See all** link.
- **History:** every entry, newest first, grouped by day (Today, Yesterday, `16 Dec`) with what you spent that day and the time of each entry. Delete an entry with the ✕ button; the app asks you to confirm first.

### Reports (week, month, year)
The **Report** tab shows, for the current week, month or year:
- total **spent**, **income** and **net**
- a **category breakdown** with bars, biggest first
- the **six previous periods** for comparison

Weeks start on Monday.

### Export to Excel
Tap **Export to Excel** on the Report tab and choose where to save. You get one `.xlsx` file that opens in Excel, Google Sheets or LibreOffice, with these sheets:

| Sheet | What's in it |
|---|---|
| Transactions | Every entry: date, time, type, category, note, amount, plus year, month and week columns for pivot tables |
| Weekly | Income, spent and net for each week since your first entry |
| Monthly | The same for each month |
| Yearly | The same for each year |
| By category | Spending per category for each month |
| Owed | Everyone you lent to: amount, dates, reminder, and whether it was received |

Amounts are real numbers, so you can sum and chart them.

### Backup and sync (optional)
Out of the box nothing leaves your phone. If you connect your own free [Supabase](https://supabase.com) project, the **Account** link on the Home screen lets you sign in with an email and password, and then:
- Every entry, loan, budget and custom category is **copied online** in the background, a couple of seconds after you change it, and again every few hours.
- Sign in on a second device and everything **appears there**, including reminders for money you lent.
- The phone's own database is still what the app reads, so it stays instant and works with no internet. Changes made offline are uploaded when you're connected again.
- If the same entry was changed on two devices, the **newest change wins**. Deleting an entry on one device deletes it on the others.
- Your data is stored in **your own** Supabase project, and each row is locked to your account, so nobody else who signs in can read it.
- Signing out stops syncing. Nothing is deleted from the phone or from the online copy.

To turn it on, see [Turn on online backup](#turn-on-online-backup-optional) below.

### Your data stays yours
- All data is kept in a local database on your phone, and it is kept until you delete it or uninstall the app. Online backup is off unless you set it up and sign in.
- Android's own backup may restore it when you move to a new phone, but that isn't guaranteed. Use **Backup and sync**, or **Export to Excel**, if you want a copy you control.
- No ads, no tracking, and no account needed. The only internet use is syncing with your own Supabase project after you sign in.

### Indian rupee formatting
Amounts use lakh and crore grouping, for example ₹1,25,000.50. Money is stored as whole paise (₹1 = 100 paise), so there are no rounding errors.

### Widgets
Four widgets, so you can check your balance or log a spend without opening the app. They refresh as soon as you save or delete an entry or change the budget, and the balance widgets also refresh about every 30 minutes (Android's minimum).

| Widget | Size | What it does |
|---|---|---|
| Balance | 2×2 | Balance and today's spend. Tap to open the app. |
| Add | 2×2 | A big **+**. Tap to open the Add screen with the number pad ready. |
| Dashboard | 4×2 | Balance, month-budget bar, and **Expense** / **Income** buttons that open the Add screen. |
| Quick add | 4×1 | **Food**, **Travel**, **Shop** and **+** chips. Each opens the Add screen with that category already picked. |

To add one: long-press an empty spot on the home screen, tap **Widgets**, find **Kharcha**, and drag it out.

## Design

The look is dark neo-brutalist: near-black background, cream borders, hard offset shadows, a yellow accent, a wide heavy heading font (Unbounded) and a monospace body font (Space Mono). Red marks expenses and green marks income.

How the interface is put together:
- **Plain, sentence-case words.** Labels read like "Spent today", "Set balance" and "Mark as received", with the same name for an action everywhere it appears.
- **One type scale.** The balance is the biggest thing on screen, then screen titles, section headings, body text and captions. Nothing is smaller than 12sp.
- **Links look like links.** Anything you can tap that isn't a button is yellow and underlined.
- **Big touch targets.** Buttons, tabs, list actions and chips are at least 48dp tall, and tappable parts announce themselves as buttons to screen readers.
- **Motion only when you act.** Buttons press into their shadow, keypad keys flash yellow, and the balance counts to its new value when an entry changes it. Nothing moves on its own. Animations follow Android's "remove animations" setting.
- **History is grouped by day**, with a daily spending total, so a long list stays readable.

Android widgets cannot use custom fonts and clip anything drawn outside their bounds, so the widgets use a plain monospace font and a flat cream border with a yellow inner edge instead of a hard shadow.

## Tech stack

| Part | Choice |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose (Material 3 for dialogs) |
| Storage | Room (SQLite), with a migration from version 1 to 2 |
| Widgets | Jetpack Glance |
| Reminders | WorkManager and notifications |
| Excel export | A small built-in `.xlsx` writer (no extra library) |
| Online backup | Supabase (Postgres, sign-in and per-user row security) over its REST API, optional |
| Build | Gradle 8.13, Android Gradle Plugin 8.13, Kotlin 2.2.20, KSP |
| Min / target SDK | 26 (Android 8.0) / 36 |

## Project structure

```
app/src/main/java/com/kharcha/app/
├── MainActivity.kt      Entry point; handles "open Add / Owed screen" requests from widgets and notifications
├── MainVm.kt            ViewModel: entries, loans, budget, custom categories, export
├── Money.kt             Rupee formatting and parsing (money is stored in paise)
├── data/
│   ├── Db.kt            Room entities (Txn, Loan), DAOs, database and migration
│   ├── Repo.kt          Add/remove, set balance, lend/receive, budget, totals, widget refresh
│   ├── Report.kt        Week/month/year summaries and the sheets for the Excel file
│   └── Xlsx.kt          Minimal .xlsx writer
├── reminder/
│   └── Reminders.kt     Scheduling and showing "collect your money" notifications
├── sync/
│   └── Sync.kt          Supabase sign-in and two-way sync (upload, download, newest change wins)
├── ui/
│   ├── Theme.kt         Colours, fonts, hard-shadow modifier, yellow button
│   └── Screens.kt       Home, Add (with Lent), History, Owed, Reports, dialogs, nav bar
└── widget/
    └── Widgets.kt       The four Glance widgets and their receivers
app/src/main/res/        Fonts, launcher icon, widget size definitions
app/src/test/            A test that writes a sample Excel file
supabase/schema.sql      The database tables and privacy rules to run once in your Supabase project
docs/                    README images and the HTML they are rendered from
```

**How money is stored:** amounts are whole numbers of paise (₹1 = 100 paise). Negative means money out and positive means money in. Lent money, repayments and balance adjustments are stored as their own types so they don't count as spending or income.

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

## Turn on online backup (optional)

You need a free Supabase account. This takes about ten minutes, once.

1. Go to [supabase.com](https://supabase.com), sign up, and create a **New project**. Pick a region near you (for India, Mumbai) and save the database password somewhere safe.
2. In the project, open **SQL Editor**, choose **New query**, paste the whole of [`supabase/schema.sql`](supabase/schema.sql), and press **Run**. This creates the tables and the privacy rules.
3. Optional, for personal use: open **Authentication, then Sign In / Providers, then Email** and turn off **Confirm email**. If you leave it on, new accounts must click a link in an email before they can sign in.
4. Open **Project Settings, then API** (or **API Keys**). Copy the **Project URL** and the **anon / publishable** key. This key is meant to be public. **Never** use the `service_role` / secret key in the app.
5. Add two lines to `local.properties` in the project root (this file is not committed to git):
   ```
   supabase.url=https://YOUR-PROJECT.supabase.co
   supabase.anonKey=YOUR-ANON-OR-PUBLISHABLE-KEY
   ```
6. Rebuild with `.\gradlew.bat assembleDebug` and install the new APK. Open **Account** on the Home screen, create an account, and your entries start syncing.

Without those two lines the app builds and works exactly as before, with no online backup.

## Install on your phone

1. Copy the APK to your phone (USB, Google Drive, or send it to yourself as a document).
2. Open it from Files. When Android asks, allow installs from that app.
3. If Play Protect warns about it, tap **More details**, then **Install anyway**. The warning appears because this is a debug build that isn't from the Play Store.

To update, install the new APK over the old one. Your data is kept, as long as you build it on the same computer (the same debug signing key).

## Roadmap

Ideas, roughly in order:

- Separate accounts (cash, bank, wallet) with transfers
- Search, and editing an existing entry
- Recurring expenses and reminders
- Budgets per category
- Import from an Excel or CSV file
- App lock (fingerprint or PIN)
- Streaks and badges for logging every day
- Partial repayments for money you lent
- Sync for the iPhone app (it has its own local storage for now)
- Real device screenshots in this README
- Release signing and a smaller release build

## Licence and credits

- Fonts: [Unbounded](https://fonts.google.com/specimen/Unbounded) and [Space Mono](https://fonts.google.com/specimen/Space+Mono), both under the SIL Open Font License.
- Visual style inspired by the Daakly app. No Daakly artwork or code is used.
- No licence has been chosen for the code yet. Until one is added, all rights are reserved by the author.
