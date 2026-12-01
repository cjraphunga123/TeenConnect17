# TeenConnect 17

Android learning and friendship app for learners aged 13–17.

## Included starter features
- Android app scaffold using Kotlin and Jetpack Compose.
- Firebase Authentication registration and sign-in.
- Learner profile creation.
- Friend request submission.
- Firebase Firestore dependencies and starter security rules.
- GitHub Actions workflow that builds and uploads a debug APK.

## Firebase setup required
1. Create a Firebase project in the Firebase Console.
2. Add an Android app with package name `za.co.teenconnect17`.
3. Download `google-services.json` and place it in the `app/` folder.
4. Enable Email/Password in Firebase Authentication.
5. Create a Cloud Firestore database.
6. Publish the rules in `firestore.rules` from the Firestore Rules console.

Without Firebase configuration, the Android project can compile, but registration, sign-in and cloud features will not connect.

## Important
This is an initial development scaffold, not a finished production service. Before real minors use it, complete accepted-friendship chat creation, block enforcement, reporting/moderation workflows, age/guardian consent and privacy review, abuse prevention, data retention/deletion, and security-rule testing. Do not store or expose learner phone numbers. Use licensed/authorised media sources for video or music rooms.

## Build
GitHub Actions builds a debug APK on pushes to `main` and manual workflow runs. Download it from the workflow run's Artifacts section after a successful build.


## Latest development milestone
- Incoming friend-request inbox with manual refresh.
- Accept and decline actions.
- Acceptance creates reciprocal friendship records.
- Friend requests now carry a display name for the inbox.
- Firestore rules updated for request decisions and friendship-gated message access.

## Safety and release status
This remains a development build, not a public-ready app for minors. The current email-based learner lookup requires a privacy redesign before launch because authenticated users can read profile documents. Add privacy-preserving usernames, verified age and guardian-consent flows, block/report enforcement, moderation, deletion/export controls and independent security testing. Private chat UI and live message delivery are not yet implemented.

## Dual-store publication preparation
See [SAFETY_AND_RELEASE_PLAN.md](SAFETY_AND_RELEASE_PLAN.md) for launch blockers and [STORE_LISTING_DRAFT.md](STORE_LISTING_DRAFT.md) for draft store copy.

The Firestore rules were tightened to prevent other learners reading profile email addresses. This means the existing email-based friend search must be replaced by private handle lookup before friend discovery can be used. Client-side Game Arena scoring has also been disabled until a trusted server-side anti-cheat function is implemented. Do not publish this prototype to the public stores yet.
