# Malafaty 1.0.15 (versionCode 16)

- Storage sections no longer dead-end: tapping a section without all-files access asks for it with a Grant now button; the Apps section asks for usage access the same way; the action continues as soon as the permission is back.
- Settings rows save with commit() and then recreate() the screen. No manual page rebuild inside a tap, no error dialog anywhere: a failing row is logged to crash-log.txt and the screen stays usable.
- 70 real use cases executed on the emulator (every settings row, every storage section, file operations, sorting, views, search, media opening, themes, language, lock, alert, with and without permissions): 70 PASS, 0 FAIL.
- 91 tests in 23 groups.
