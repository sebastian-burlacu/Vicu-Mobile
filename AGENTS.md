# AGENTS.md - Vicu for Android and iOS

Guidance for Codex and other coding agents.

**[`CLAUDE.md`](CLAUDE.md) is the single source of truth for this repository.** Read it in full before
changing anything: commands and the build gate, the technology stack, module and package layout, the
MVVM and Room data layer, the offline-first sync engine, the Vikunja API v2 endpoint table, the
cross-app contract and its fixtures, collaboration, custom lists / routines / synced preferences, the
AI assistant, guided organizing, the day planner, authentication, reminders and widgets, the design
system, testing, CI and releases, iOS, and the numbered Key Gotchas.

This file deliberately does not restate it. It used to, and drifted: it described Room schema version
3 (it is 5), an Android-only app with no `iosMain`, no collaboration, planner, assistant or guided
sessions, the old gate without `:shared:compileCommonMainKotlinMetadata`, and a version bump in
`app/build.gradle.kts` (it is `version.properties`). A second copy of the same facts is how that
happened, so keep the facts in one place and update `CLAUDE.md` when they change.

## The rules that are worth repeating

- **The gate is `./gradlew test lint assembleDebug :shared:compileCommonMainKotlinMetadata`.** CI runs
  exactly that. There is no ktlint or detekt; keep `lint` free of errors. JDK 17 or newer.
- **Device commands go only to the emulator `emulator-5554`** (`adb -s emulator-5554`,
  `ANDROID_SERIAL=emulator-5554`). Never to a physical phone, never a bare `adb`, `-d`, `-e` or
  `adb connect`. iOS tooling drives simulators only.
- **`commonMain` is not Android**: no `android.*`, no `java.*`, no `String.format`, no
  `Dispatchers.IO` (use `AppDispatchers.io`). `:shared:compileCommonMainKotlinMetadata` catches it.
- **Vikunja writes are merge patches.** Send only changed fields; a whole-object update zeroes
  fields on the server. Clear a due date with `"due_date": null`; the null date is
  `0001-01-01T00:00:00Z`.
- **Time comes from `TimeSource`, the day from `DayClock`, date text from `DateDisplay`, colour from
  the theme and `LocalVicuColors`.** Never read the clock or hard-code a colour or a date string in
  a screen.
- **Behavior that both apps share is a contract.** Change the doc and the fixture in
  `test-fixtures/` first, in this repo and the desktop repo, in the same release.
  `SharedContractIdentityTest` compares them with a desktop checkout next to this repo
  (`VICU_DESKTOP_DIR` overrides; it skips when absent, so clone the desktop repo before touching a
  fixture).
- **A new constructor parameter means a Koin edit** (`shared/.../di/KoinModules.kt`,
  `app/.../di/AppModule.kt`); the compiler does not check it. Run `KoinGraphTest` after any DI
  change, `IosKoinGraphTest` after any iOS one.
- **Room schema changes**: add a `Migration` in `DatabaseMigrations.kt` and commit the new exported
  `shared/schemas/N.json`.
- Several files are CRLF or mixed. Edit them in place without converting whole files; write new
  files with LF.
