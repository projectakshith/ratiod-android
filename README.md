<img width="1867" height="369" alt="ratio'd" src="https://github.com/user-attachments/assets/cf152291-6290-431a-bf97-448f42a21586" />

# ratio'd for Android

The SRM student dashboard as a native Android app: attendance, marks, timetable and the academic calendar, synced straight from Academia and the Student Portal.

It's Kotlin and Jetpack Compose on top of a small Rust core that handles the SRM logins and parsing. Account data never leaves your phone.

## Get it

Grab the latest APK from [Releases](https://github.com/projectakshith/ratiod-android/releases/latest) and allow installs from your browser or file manager when Android asks. After that the app updates itself: it checks GitHub Releases and hands the new APK to Android's installer.

## What it does

- **Attendance**, with how many classes you can skip or need to attend, and a predictor for planned leave or OD.
- **Marks**, with every assessment and a target calculator for the grade you want.
- **Timetable** for each day order, custom classes, cancellations, and an image export you can save or share.
- **Calendar** with day orders, holidays and exams.
- **Class reminders** before each class, as local notifications.
- **Two styles**, minimalist and brutalist, each with its themes.

## Building

You'll need the Android SDK and NDK, Rust (stable) and [`cargo-ndk`](https://github.com/bbqsrc/cargo-ndk) (`rustup target add aarch64-linux-android x86_64-linux-android`). Gradle builds the Rust core itself.

```sh
cd android && ./gradlew assembleRelease
```

Without signing variables the release build is signed with your debug key. Set `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` to sign it for real. Pushing a `vMAJOR.MINOR.PATCH` tag builds a signed APK in CI and attaches it to a release, using the same values as repository secrets.

Debug builds can load made-up demo data, which is handy for checking screens without an SRM account:

```sh
adb shell am start -n com.ratiod.portalprobe/.MainActivity --es seed demo
```

The academic calendar lives in `android/app/src/main/assets/calendar_data.json`. `tools/` has the scripts that generate the icon and avatar Kotlin; run `npm install` there first.

## Layout

- `android/`: the app (Kotlin, Compose).
- `native/ratiod-core`: logins, portal and Academia parsing, the sync (Rust).
- `native/tinyocr`: on-device CAPTCHA reading for the portal.
- `tools/`: code generators and an APK check.

## Thanks

- [Lucide](https://lucide.dev) for the icons (ISC) and [DiceBear](https://dicebear.com) Croodles by Vijay Verma for the avatars (CC BY 4.0).
- Afacad, Montserrat and Frank Ruhl Libre fonts (OFL, licences in `android/app/src/main/assets/licenses/fonts`).

ratio'd isn't affiliated with SRM. Use it at your own risk.
