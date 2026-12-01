# TeenConnect17 release signing setup

The Android release workflow is configured, but it will only produce signed APK/AAB files after the publisher creates a private upload key and adds it to GitHub Actions secrets.

## 1. Create and protect the upload key

Run this on a trusted computer or private Codespaces terminal with Java 17 installed. Do not run it in a public/shared terminal and do not commit the resulting file.

```bash
keytool -genkeypair -v \
  -keystore teenconnect17-upload.jks \
  -alias teenconnect17 \
  -keyalg RSA -keysize 4096 -validity 10000
```

Choose strong, unique passwords when prompted. Record them in a reputable password manager. Keep at least two encrypted backups of the JKS file. Losing this key can prevent future APK updates from being signed consistently.

## 2. Convert the keystore to Base64

Linux / Codespaces:

```bash
base64 -w 0 teenconnect17-upload.jks
```

macOS:

```bash
base64 < teenconnect17-upload.jks | tr -d '\\n'
```

Copy the resulting Base64 string. Do not paste the JKS file or passwords into source code, issues, chat, or commits.

## 3. Add four GitHub Actions secrets

Open the repository's Settings → Secrets and variables → Actions → New repository secret. Add:

- `ANDROID_KEYSTORE_BASE64`: the Base64 output from step 2
- `ANDROID_KEYSTORE_PASSWORD`: the keystore password
- `ANDROID_KEY_ALIAS`: `teenconnect17`
- `ANDROID_KEY_PASSWORD`: the key password

Never put these values in workflow YAML or commit them to Git.

## 4. Run the release workflow

Open Actions → Android APK and Release → Run workflow. If all four secrets are present, the workflow builds and verifies:
- `app-release.apk` for Uptodown
- `app-release.aab` for Google Play

The release artifacts are uploaded as `TeenConnect17-signed-release`.

## Important release identity rule

Keep the keystore, alias and passwords private and backed up. Do not generate a different key for every update. Increase `versionCode` for every new release. If Google Play App Signing is used, follow the Play Console's upload-key setup and recovery process.

## Publication gate

A signed build is not proof that the app is safe or store-approved. The current app is still a prototype: ageBand is self-declared, there is no verified guardian-consent workflow, no complete moderator/admin system, no production reporting/block enforcement across all interactions, and no published privacy policy or independent security/legal review. Keep public launch on hold until those are implemented and verified for each launch country.
