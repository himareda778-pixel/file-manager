# Malafaty 1.0.11 (versionCode 12)

- **Storage capacity** now comes from the device: `StorageStatsManager.getTotalBytes(UUID_DEFAULT)` (whole volume) rounded GiB-aware, with `StatFs` on the data partition as the fallback. This is the same order the 1.7.x build used; the 1.0.x rebuild had dropped `PACKAGE_USAGE_STATS` and only read the partition, which is why a 128 GB phone read 105. Sizes are printed in decimal units, like Android Settings.
- **Settings** rows run through a guard: a failing row shows the error text with a copy button instead of closing the app, and an uncaught exception is written to a file that the home screen offers to show.
- **Search** is pinned to the bottom edge above the navigation bar inset and opens the search screen.
- 85 tests in 17 groups, all green.
