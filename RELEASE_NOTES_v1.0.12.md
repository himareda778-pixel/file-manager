# Malafaty 1.0.12 (versionCode 13)

- Storage: the capacity now comes from the application-wide StorageStatsManager instance, so every screen reads the same whole-volume number (128 GB on a 128 GB phone) instead of falling back to the data partition (105 GB). Verified on an emulated 128 GiB device: capacity 128000000000, partition 112742891520, free 59999997952, used 68000002048, system 68000002048, and the four parts add up to used.
- Search pill pinned to the bottom edge above the navigation bar inset, tappable, opens search.
- Settings rows guarded; uncaught exceptions land in a crash card on the home screen.
- 87 tests in 19 groups.
