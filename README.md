# Aura-Source (Private)

Private multi-app source repository for **Aura App Store**.

## Structure
- `.github/workflows/build-and-release.yml` — Builds, aligns, signs, and publishes any app directly to `Gopiji1122/Aura-App-Store`.
- `StudyTracker/` — Banking & UPI-safe Zero-Accessibility Study Tracker Android app.
- Add more apps as top-level folders (e.g. `AuraPDF/`, `AuraAI/`, `AuraAudio/`).

## How to Release an Update
1. Push your updated app code into its folder.
2. Open **Actions → Build, Sign & Release to Aura App Store → Run workflow**.
3. Pick the app folder, enter version (e.g. `v1.0.0`), add release notes, and tap **Run workflow**.
4. The signed APK is automatically published to `Aura-App-Store` and appears live on your store website!

- **AuraMusicPlayer** (`com.aura.music`) — Offline Music Player
