# Malafaty 1.0.14 (versionCode 15)

- Storage card: six sections (system, apps, images, videos, documents, other) with a legend line under the bar, each with its own coloured dot, name and size. Sizes show a decimal when there is a fraction (68.4 GB, 128 GB).
- System = capacity - data partition (the real gap); everything unclassified goes to "other"; the six always add up to used.
- Permissions are asked on first launch in one clear dialog (all files, media, usage access); the Permissions row in Settings opens the same screens again.
- Every exception a settings row catches is written to crash-log.txt with the row name and stack trace, and shown by a new "Error report" row in Settings and by the home-screen card.
- Pictures and videos open with the phone's own picker; the in-app viewer and the viewer question are gone.
- No file name or size under pictures and videos in the grid.
- The storage notification uses the app's own folder icon instead of the system warning icon (that was the exclamation mark in the status bar).
- 89 tests in 21 groups.
