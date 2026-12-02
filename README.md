# SplitSmart (Team 19)

CSCI 310 Fall 2026, Project A. An Android app (Java) that lets USC students and alumni share expenses in groups, see who owes whom, record payments made outside the app, and remind each other to pay. Data is stored in Firebase (Authentication and Cloud Firestore).

Team: Chenyang Wang, Alina Du, Dawi Yoon, William Wang, Yang Chen.

## Features

- **Accounts.** Register with a name, `@usc.edu` email, 10-digit USC ID and password, then log in with email and password. Only the name can be changed later.
- **Groups.** The creator owns the group and is the only one who can add members (by USC email), rename it or delete it. Deleting a group also deletes its records. Every member can see the group and its members.
- **Expenses.** Title, amount, category (Food, Housing, Transportation, Entertainment or Other), one payer, at least two participants, a split method, an optional note and an automatic date. Any member can add one; only its creator can edit or delete it.
- **Splits.** Equal, exact amounts or percentages. Shares are whole cents and always add up to the full amount ($10.00 split three ways is $3.34, $3.33 and $3.33).
- **Balances.** For each group, what each member owes you or you owe them, plus separate "To receive" and "To pay" totals. Debts between two people add up and cancel out, and are never passed on to a third person.
- **Payments.** Either person can record a payment between two members, up to the amount currently owed. An expense is locked once a later payment exists between its payer and a participant; deleting that payment unlocks it.
- **History.** All expenses and payments in a group, with search (case-sensitive), filters by type, category and member, newest- or oldest-first sorting, and a details screen for each record.
- **Monthly summary.** For a chosen month: the number of expenses, total spending and the total for each category.
- **Payment reminders.** See below.

## Improvements since Project 2.4

1. **In-app payment reminders** (new feature requested by our customer).
   - On the Balances screen, a **Remind** button appears next to each member who owes you. It sends a reminder for the amount they currently owe. The same reminder can't be sent again while the first one is still unread.
   - A **Reminders** button on the group list shows how many unread reminders you have, and the count updates by itself.
   - The Reminders screen lists the reminders you've received, newest first. Each one shows who sent it, the amount, the group and the date.
   - You can mark each reminder as read or unread. Only the person who received it can change this.
   - Reminders and their read/unread state are stored in Firestore, so they're still there after closing the app or logging in on another device.
2. **Bug fix: only the signed-in member can add records.** Project 2.4 testing found that a signed-out user could still add an expense or a payment. Now an expense or payment can only be added by the signed-in user, as its creator.
3. **All Project 2.4 system tests pass.** Two tests were failing because Firebase wasn't started in the second test process and screen animations were left on during tests. Both are fixed.
4. **New tests** for reminders: 5 unit tests and 5 system tests (listed below).

## Running the app

1. Open the project folder in Android Studio. `app/google-services.json` is included and connects the app to our Firebase project.
2. **File → Sync Project with Gradle Files**, then run the app on an emulator or phone (Android 7.0, API 24, or newer).
3. Register an account, create a group and add a second registered account as a member.

The Firestore database uses test-mode rules, which stop all reads and writes after the date set in Firebase console → Firestore → Rules. Extend that date before any demo.

## Tests

| Suite | Kind | Tests | What it covers |
|---|---|---|---|
| `PartAAccountGroupTest` | Unit | 5 | Account and group rules |
| `PartBWhiteBoxTest` | Unit | 5 | Expense validation, editing and deleting |
| `PartCWhiteBoxTest`, `PartCSplitAndSummaryTest` | Unit | 5, 17 | Splits and monthly summaries |
| `BalanceAndSettlementTest` | Unit | 31 | Balances, payment limits and locking |
| `HistoryFilterTest`, `HistoryServiceTest` | Unit | 22, 5 | History search, filters and sorting |
| `IntegrationRegressionTest`, `UITest` | Unit | 5, 5 | Edge cases in splits, expenses and money input; registration checks and on-screen formatting |
| `ReminderServiceTest` | Unit | 5 | Who can send a reminder, for what amount, duplicates, and who can mark it read |
| `PartAAccountsGroupsTest` | System | 5 | Registering, logging in, profiles and groups |
| `PartBBlackBoxTest` | System | 6 | Expense forms, editing and permissions |
| `PartCBlackBoxTest` | System | 5 | Split choices and the monthly summary |
| `FullAppIntegrationTest` | System | 12 | The whole app, including two users and the signed-in check |
| `RemindersBlackBoxTest` | System | 5 | Sending, viewing, marking and keeping reminders |

Unit tests run on the computer. System tests run the real app on an Android emulator against local Firebase emulators, so they never touch the shared database. The detailed Project 2.4 test cases are in `docs/part-a-testing.md`, `docs/part-b-testing.md` and `docs/part-c-testing.md`.

### How to run them

You need JDK 25, Android SDK platform 37, Node.js and the Firebase CLI (`npm install -g firebase-tools`).

**Unit tests**, from the project folder:

```sh
./gradlew testDebugUnitTest --no-watch-fs
```

**System tests**:

1. Start an Android emulator (API 36).
2. In a separate terminal, from the project folder, start the local Firebase emulators. No Firebase login is needed.

   ```sh
   firebase emulators:start --only auth,firestore --project demo-splitsmart --config tests/firebase/firebase.json
   ```

3. Run all system tests:

   ```sh
   ./gradlew connectedDebugAndroidTest --no-watch-fs
   ```

   Or run one suite, for example:

   ```sh
   ./gradlew connectedDebugAndroidTest --no-watch-fs -Pandroid.testInstrumentationRunnerArguments.class=com.team19.splitsmart.RemindersBlackBoxTest
   ```

You can also right-click a test file in Android Studio and choose **Run**. Results are saved to `app/build/reports/tests/testDebugUnitTest/index.html` (unit) and `app/build/reports/androidTests/connected/debug/index.html` (system). Restart the Firebase emulators to clear the test accounts.

## Known limitations

- Passwords need at least 6 characters, because Firebase Authentication requires it.
- History search is case-sensitive.
- Other members see your changes after they reopen the screen.
