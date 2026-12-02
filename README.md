# TrojanRideshare

Android app for USC students to organize shared Uber/Lyft rides: sign up with a USC email, post or find rides, request to join, and split the final cost. CSCI 310, Team 17.

## Improvements since Project 2.4

Project 2.5 finished the requirements from our Project 2.1 spec that were still missing.

| # | Improvement | Requirement (Project 2.1) | How to see it |
|---|---|---|---|
| 1 | **Overdue payments block new rides.** A rider whose share is more than 7 days unpaid can't create a ride or send a join request until they pay. A dialog says how much they owe and opens Payments. | 6.1 d, step 8 | Have an organizer record a cost on a completed ride, leave the rider's share unpaid for 7 days (or change `assignedAt` in Firestore), then try Create Ride or Join as that rider. |
| 2 | **"Fully reimbursed" notification.** Once every rider on a ride has marked their share paid, the organizer gets one notification. | 6.1 d, end situation | As every rider, mark your share paid, then open Home or Payments as the organizer and check the bell. |
| 3 | **Receipt photo as proof.** When recording the final cost, the organizer can attach a photo of the Uber or Lyft receipt. Everyone on the ride can open it with **View receipt** on the ride's payment page, and the organizer can add or replace it there later. | 6.1 d, start situation | Record Cost → Attach receipt photo → Review and save, then open the ride's payment page. |
| 4 | **Overdue banner on your profile.** Your own profile now warns you about any overdue share, not only shares an organizer flagged, and tapping it opens Payments. | 6.1 d, step 7 | Same setup as item 1, then open Profile. |
| 5 | **Rides complete on their own.** An On Time or Delayed ride is marked Completed 3 hours after its departure, the next time its organizer opens Home or their Profile. Riders are notified as before, and the organizer can still complete it by hand any time after departure. | 6.1 b, step 12 | Create a ride, wait 3 hours past departure (or change `departureTime` in Firestore), then open Home as the organizer. |

Under the hood:
- New classes: `OverduePaymentGate`, `RideAutoCompleteService`, `ReceiptDataAccess`, `ReceiptImage`, `ReceiptPicker`, `OverdueDialog`.
- Receipts are stored in a new `receipts/{rideId}` Firestore collection as a compressed JPEG of at most 700 KB, because Firebase Storage needs the paid plan. `firestore.rules` lets only the ride's organizer write a receipt and only people on the ride read it. Deploy the rules with `firebase deploy --only firestore:rules`.
- 30 new JUnit tests (286 in total, all passing): `OverduePaymentGateTest`, `RideAutoCompleteServiceTest`, `ReceiptImageTest`, plus new cases in `CreateRideServiceTest`, `JoinRequestServiceTest`, `PaymentNotificationsTest` and `PaymentServiceTest`.

## Requirements

- Android Studio (latest stable) with JDK 17 or newer
- An Android emulator or device on API 24+ (we test on a Pixel 4, API 33)
- Node.js and the Firebase CLI (`npm install -g firebase-tools`), only for the instrumented tests

## Run the app

1. Open the project root in Android Studio and let Gradle sync.
2. Add a Google Places key to `local.properties` in the project root (needed for the origin and destination pickers):
   ```
   PLACES_API_KEY=your_key_here
   ```
3. `app/google-services.json` is already in the repo, so the app connects to our Firebase project.
4. Pick an emulator and press Run, or from a terminal:
   ```sh
   ./gradlew installDebug
   ```
5. Create an account with any `@usc.edu` email, a 10-digit USC ID and a graduation year within the next six years.

## Run the tests

### White-box (JUnit, no emulator needed)

```sh
./gradlew testDebugUnitTest
```
Report: `app/build/reports/tests/testDebugUnitTest/index.html`

Coverage (JaCoCo):
```sh
./gradlew createDebugUnitTestCoverageReport
```
Report: `app/build/reports/coverage/test/debug/index.html`

### Black-box (Espresso)

The ride detail and payment tests need the local Firebase emulators. Start them in one terminal and leave them running:
```sh
firebase emulators:start --only auth,firestore --project demo-trojanrideshare
```
Then start an Android emulator and, in a second terminal:
```sh
./gradlew connectedDebugAndroidTest
```
Report: `app/build/reports/androidTests/connected/debug/index.html`

To run one class or one test:
```sh
./gradlew connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.trojanrideshare.app.ui.auth.SignUpActivityTest
./gradlew connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.trojanrideshare.app.ui.auth.SignUpActivityTest#signUp_rejectsNonUscEmails
```

The sign-up, login, create-ride and search tests stop at form validation, so they pass without the Firebase emulators. The ride detail and payment tests are skipped if the emulators are not reachable.
