# Working on Tartarus Dialer

Small team, simple rules.

## Setup
1. Install Android Studio (current stable). Gradle JDK must be 17 to 21 (the bundled **jbr-21** is fine). JDK 25 does not work with Gradle 8.9.
2. Clone, then **File > Open** the folder and let Gradle sync.
3. Run on a phone (USB debugging) or an emulator.

Command line: `./gradlew assembleDebug` (needs the Android SDK; set `sdk.dir` in `local.properties`, which Android Studio creates and Git ignores).

## Branches
- `main` always builds and runs.
- One branch per piece of work: `phase-4-accessibility`, `fix-phonebook-search`, and so on.
- Open a pull request into `main`; the other person looks it over and merges. The Build check must be green.

## Commits
Short, plain sentences: "Add call confirmation dialog". One idea per commit.

## Design rules (from the brief in `docs/`)
- Simple, accessible, bloat-free. Large touch targets, large text, clear labels.
- No third-party libraries, ads, accounts, analytics or tracking. Nothing leaves the phone.
- Request only the permissions actually needed.
- Every control needs a TalkBack label (`contentDescription`).
- Test on a real phone, and with a large font and display size.

## Where things are
See "Project layout" in `README.md`. Colours are in `values/colors.xml`, user-facing text in `values/strings.xml`. The highlight colour is applied through `Accent.java` using `android:tag="a:..."` markers in layouts.
