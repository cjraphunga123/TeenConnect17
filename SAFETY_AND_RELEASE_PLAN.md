# TeenConnect17 — safety and release readiness

## Current state
This repository contains a development prototype. It is not approved for public use by learners aged 13–17. A successful debug APK is not a production release.

## Safety blockers before public launch
- Replace self-declared ageBand with a lawful, privacy-preserving age assurance and guardian consent process appropriate to the countries served.
- Add guardian controls for social features, including the ability to enable/disable them.
- Build and test block enforcement, user reporting, moderator review queues, escalation and account suspension.
- Add data minimisation, retention schedules, account deletion and data access/export workflows.
- Remove email-based learner discovery. The app's current profile lookup by email no longer works with the tightened rules; implement unique public handles backed by a trusted server lookup that never exposes email addresses.
- Build private messaging only after friendship checks, block checks, rate limits, reporting and moderation are enforced server-side.
- Add a trusted server function for game scoring. Client-side score writes are disabled in Firestore rules; do not issue or redeem points until server-side anti-cheat validation exists.
- Review Watch Together against licensed content provider terms. Room URLs must be authorised streams; do not scrape, rebroadcast or embed unlicensed films.
- Perform independent security testing, abuse testing and privacy/legal review for South Africa and every intended launch market.

## Technical release blockers
- Review and test Firestore rules in the Firebase Emulator Suite. Do not deploy untested rules to a live project.
- The rules intentionally make user profiles readable only by their owner. Current email-based friend search therefore must be replaced before friend discovery is usable.
- Publish reviewed rules in Firebase Console only after emulator tests pass.
- Confirm Firebase Authentication, Firestore region, App Check enforcement, backups, monitoring and incident response.
- Configure a protected Android signing key. Never commit keystore files or passwords to Git.
- Build a signed release APK for Uptodown and a signed AAB for Google Play. Increment versionCode for every release.
- Test on supported Android devices, including small screens, slow networks, account recovery and app updates.

## Distribution plan
### Uptodown
Use the Uptodown Developers Console. Submit the signed APK, app icon, screenshots, description, support contact and privacy policy. Complete their review process.

### Google Play
Create the Play Console app entry, upload the signed AAB, complete App content declarations, Data safety, Target audience and content, content rating, privacy policy, app access instructions and testing/release tracks. Meet any testing requirements shown for the developer account.

## Launch gate
Do not enable public registration, open chat, media exchange, points redemption or public distribution until all applicable safety, legal, privacy, technical and store-review blockers are signed off.
