# Neuro module updates

The Android app is a local APK and does not open a website. At launch it checks
`android-updates/manifest.json` from this repository's raw GitHub file endpoint.
Each module entry must contain:

- `id`: 1–60 characters from letters, digits, dot, underscore, hyphen
- `url`: HTTPS URL under `raw.githubusercontent.com/kot27833/line/`
- `sha256`: lowercase SHA-256 of the exact JavaScript file

Verified module files are stored in the app's private internal storage and injected
into the local UI. Existing modules remain available if the network is unavailable.

**Security note:** SHA-256 detects corrupted or mismatched downloads, but the
manifest itself is not cryptographically signed yet. Before distributing this
mechanism to other people, add an Ed25519 signature pinned in the APK and protect
the release key. Never treat an unsigned update feed as a production-grade trust
boundary. Native Android code and permissions still require a new APK.
