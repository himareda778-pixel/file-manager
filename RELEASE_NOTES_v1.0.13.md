# Malafaty 1.0.13 (versionCode 14)

- Storage breakdown fixed: the system segment is now the real gap between the advertised capacity and the data partition, and everything the categories do not account for lands in "other" instead of being piled onto the system.
  On the emulated 128 GB phone: capacity 128000000000, partition 112742891520, free 59999997952, used 68000002048, system 15257108480 (15 GB), other 52742893568 (53 GB); the four segments add up to used.
- Per-app storage shows "Not available" when the number cannot be read, never a false zero.
- 87 tests in 19 groups.
